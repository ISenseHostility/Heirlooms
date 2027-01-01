#!/usr/bin/env python3
"""Plays the real game with the mod, on a screen that doesn't exist, by adding test/clienttest to a copy of the mod.

    python3 test/clienttest.py --accept-eula                         one player on every version and loader, then two on a server
    python3 test/clienttest.py --accept-eula --only forge-26.1       only that loader and version (can be repeated)
    python3 test/clienttest.py --accept-eula --alone                 only the tests with one player (or --together)

One player mines until a pickaxe breaks, crafts the Keepsake with a new one, fights, farms and looks at tooltips. After that,
two players join a server with the finished jar: one breaks a tool, and the other one makes an heirloom of it.

Look at the screenshots yourself: they're in build/clienttest/screenshots/. Needs Java 25 in JAVA_HOME, with Java 17 and 21 next
to it, and Xvfb. Two players need three programs at once, so they never run next to anything else.
"""
import argparse
import concurrent.futures
import contextlib
import os
import re
import shutil
import signal
import subprocess
import sys
import threading
import time

import jartest
from jartest import MINECRAFT, NEWEST, Problem, Server, TARGETS, number
from servertest import LOADERS, ROOT, VERSIONS, add_mixins, copy_mod

WORK = ROOT / 'build' / 'clienttest'
SHOTS = WORK / 'screenshots'
COMBINATIONS = [f'{loader}-{target}' for target in VERSIONS for loader in LOADERS]
TOGETHER = [f'{loader}-{target}' for target in ('1.20.1', '1.21.1', MINECRAFT[NEWEST]) for loader in LOADERS]
# Gradle runs the mod without the file that Forge 1.20.1 needs for the names in the finished jar
DEVELOPMENT = "Reference map 'toolheirlooms.refmap.json' .* could not be read. If this is a development environment"
# The first run prepares Minecraft, which can take a while
TIMEOUT = 30 * 60
OPTIONS = '''pauseOnLostFocus:false
onboardAccessibility:false
tutorialStep:none
skipMultiplayerWarning:true
joinedFirstServer:true
renderDistance:4
simulationDistance:5
maxFps:30
guiScale:2
graphicsMode:0
'''


def language(loader, target):
    """Every combination tries another translation, so that the 17 jars together try them all."""
    languages = sorted(path.stem for path in (ROOT / 'common/src/main/resources/assets/toolheirlooms/lang').glob('*.json') if path.stem != 'en_us')
    return languages[COMBINATIONS.index(f'{loader}-{target}') % len(languages)]


def prepare(copy, project, arguments):
    """A copy of the mod with the test in it, that starts the game with these arguments."""
    copy_mod(copy, ROOT, ('clienttest',))
    add_mixins(copy, 'client', ['ClientTestMixin', 'ClientTestMouse', 'ClientTestMining', 'ClientTestHand', 'ClientTestScreen'])
    # Their Gradle plugin can't add arguments from the command line
    for script in (copy / 'neoforge' / 'build.gradle', copy / 'forge' / 'legacy-forge.gradle'):
        text = script.read_text()
        changed = text.replace('            client()\n', '            client()\n            programArguments.addAll(' + ', '.join(f"'{a}'" for a in arguments) + ')\n', 1)
        if changed == text:
            raise Problem(f'{script} has no client run anymore')
        script.write_text(changed)
    run = copy / project / 'runs' / 'client'
    shutil.rmtree(run, ignore_errors=True)
    (run / 'saves').mkdir(parents=True)
    (run / 'options.txt').write_text(OPTIONS)
    return run


class Game:
    """The real game on a screen of its own."""

    def __init__(self, copy, loader, target, arguments, role, log):
        self.log = log
        legacy = target == '1.20.1' and loader == 'neoforge'
        project = 'forge' if legacy else loader
        self.run = prepare(copy, project, arguments)
        read, write = os.pipe()
        self.screen = subprocess.Popen(['Xvfb', '-displayfd', str(write), '-screen', '0', '1280x720x24', '-nolisten', 'tcp'], pass_fds=[write],
                                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        os.close(write)
        with os.fdopen(read) as answer:
            self.display = f':{answer.readline().strip()}'
        runtime = copy / 'xdg'
        shutil.rmtree(runtime, ignore_errors=True)
        runtime.mkdir(mode=0o700)
        command = ['./gradlew', f':{project}:runClient', f'-Pmc={target}', '--console=plain', '--no-daemon'] + ['-Plegacy_neoforge'] * legacy
        if loader == 'fabric' or (loader == 'forge' and target != '1.20.1'):
            command.append(f"--args={' '.join(arguments)}")
        with open(log, 'wb') as out:
            self.process = subprocess.Popen(command, cwd=copy, stdin=subprocess.DEVNULL, stdout=out, stderr=subprocess.STDOUT, start_new_session=True, env={
                **os.environ, 'CI': 'true', 'CLIENTTEST_ROLE': role, 'CLIENTTEST_LANGUAGE': language(loader, target), 'DISPLAY': self.display,
                'XDG_RUNTIME_DIR': str(runtime), 'LIBGL_ALWAYS_SOFTWARE': '1',
                'SDL_VIDEO_FORCE_EGL': '1', 'SDL_VIDEO_X11_FORCE_EGL': '1'})

    def results(self):
        """What the test found, once it's done."""
        file = self.run / 'clienttest.log'
        text = file.read_text(encoding='utf-8') if file.exists() else ''
        done = re.search(r'^DONE passed=(\d+) failed=(\d+)$', text, re.MULTILINE)
        if not done:
            return None
        problems = re.findall(r'^FAIL (.*)', text, re.MULTILINE)
        if problems:
            raise Problem('; '.join(problems))
        return int(done[1])

    def wait(self):
        deadline = time.time() + TIMEOUT
        while time.time() < deadline:
            passed = self.results()
            if passed is not None:
                return passed
            if self.process.poll() is not None and self.results() is None:
                raise Problem(f'the game stopped, see {self.log}')
            time.sleep(1)
        raise Problem(f'the test never finished, see {self.log}')

    def close(self, name):
        try:
            file = self.run / 'clienttest.log'
            if file.exists():
                for label, picture in re.findall(r'^SCREENSHOT (\S+) .*?([\d._-]+\.png)', file.read_text(encoding='utf-8'), re.MULTILINE):
                    source = self.run / 'screenshots' / picture
                    if source.exists():
                        shutil.copy2(source, SHOTS / f'{name}-{label}.png')
            if self.process.poll() is None:
                # What was on the screen, in case the game waits for a click
                subprocess.run(['import', '-window', 'root', '-display', self.display, str(SHOTS / f'{name}-screen.png')], stderr=subprocess.DEVNULL, timeout=30)
        finally:
            try:
                os.killpg(self.process.pid, signal.SIGKILL)
            except ProcessLookupError:
                pass
            self.process.wait()
            self.screen.terminate()
            self.screen.wait()


worlds = threading.Lock()
# Every game with Forge downloads the sounds to the same place, and two of them at once break each other's files
forge = threading.Lock()


def flat_world(target):
    """An empty flat world, made by a server because the game itself needs a lot of clicks for one."""
    mc = TARGETS[target]['minecraft_version']
    world = WORK / 'worlds' / mc
    with worlds:
        if not world.exists():
            folder = jartest.install('fabric', mc)
            with Server(folder, 'fabric', mc, None, WORK / f'world-{mc}.log') as server:
                server.ready().stop()
            shutil.copytree(folder / 'world', world)
    return world


def alone(combination):
    loader, target = combination.split('-', 1)
    with forge if loader == 'forge' else contextlib.nullcontext():
        return play_alone(combination, loader, target)


def play_alone(combination, loader, target):
    world = flat_world(target)
    game = Game(WORK / target, loader, target, ['--username', 'Miner', '--quickPlaySingleplayer', 'test'], 'single', WORK / f'{combination}.log')
    # Gradle takes longer to start the game than this takes
    shutil.copytree(world, game.run / 'saves' / 'test')
    try:
        passed = game.wait()
    finally:
        game.close(combination)
    jartest.check_log(game.log, DEVELOPMENT)
    return f'{passed} checks'


def together(combination):
    loader, target = combination.split('-', 1)
    mc = TARGETS[target]['minecraft_version']
    folder = jartest.install(loader, mc)
    games = {}
    with Server(folder, loader, mc, jartest.jar_for(loader, mc, 'finished'), WORK / f'{combination}-server.log') as server:
        server.ready()
        server.command('forceload add -8 -8 8 28', r'[Mm]arked|[Ff]orce')
        for command in ('fill -4 99 -8 4 99 8 minecraft:stone_bricks', 'fill -4 99 20 4 99 28 minecraft:stone_bricks'):
            server.command_when_loaded(command, r'Successfully filled')
        server.command_when_loaded('setblock 0 101 2 minecraft:deepslate', r'Changed the block')
        try:
            for role, name, copy in (('miner', 'Miner', WORK / target), ('crafter', 'Crafter', WORK / f'{target}-second')):
                games[role] = Game(copy, loader, target, ['--username', name, '--quickPlayMultiplayer', f'127.0.0.1:{server.port}'], role,
                                   WORK / f'{combination}-{role}.log')
            for name in ('Miner', 'Crafter'):
                server.wait(rf'{name} joined the game', timeout=TIMEOUT)
            # The name is JSON in a string until Minecraft 1.21.5
            damage = ("{Damage:249,display:{Name:'\"Old Faithful\"'}}" if number(mc) < [1, 20, 5]
                      else "[damage=249,custom_name='\"Old Faithful\"']" if number(mc) < [1, 21, 5] else '[damage=249,custom_name="Old Faithful"]')
            server.command('tp Crafter 0.5 100 24.5', r'Teleported Crafter')
            server.command('tp Miner 0.5 100 0.5', r'Teleported Miner')
            server.command(f'item replace entity Miner weapon.mainhand with minecraft:iron_pickaxe{damage}', r'Replaced (a|1) slot')
            passed = games['miner'].wait()
            # The Keepsake lies on the ground, and the other player walks over it
            server.command('tp Miner 0.5 100 24.5', r'Teleported Miner')
            server.command('setblock 0 101 2 minecraft:crafting_table', r'Changed the block')
            server.command('tp Crafter 0.5 100 -2.5 0 0', r'Teleported Crafter')
            server.command('give Crafter minecraft:diamond_pickaxe', r'Gave')
            passed += games['crafter'].wait()
            server.stop()
        except Problem:
            # Where everything was, for the log
            for question in ('Miner Pos', 'Crafter Pos', 'Crafter Inventory', '@e[type=item,limit=1] {}'):
                server.command(f'data get entity {question}'.replace(' {}', ''), 'entity data|No entity|[Ee]rror|<--')
            raise
        finally:
            for role, game in games.items():
                game.close(f'{combination}-{role}')
    jartest.check_log(server.log)
    for game in games.values():
        jartest.check_log(game.log, DEVELOPMENT)
    return f'{passed} checks, two players'


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--accept-eula', action='store_true', help='you accept https://aka.ms/MinecraftEULA for the servers it starts')
    parser.add_argument('--only', action='append', choices=COMBINATIONS, metavar='LOADER-VERSION', help='only this one, such as forge-26.1')
    parser.add_argument('--alone', action='store_true', help='only the tests with one player')
    parser.add_argument('--together', action='store_true', help='only the tests with two players on a server')
    parser.add_argument('--no-build', action='store_true', help='the server uses the jars from the last time again')
    parser.add_argument('--jobs', type=int, default=2, help='how many games with one player to run at once (default: 2)')
    options = parser.parse_args()
    if not options.accept_eula:
        parser.error('Minecraft servers only start with --accept-eula, see https://aka.ms/MinecraftEULA')
    SHOTS.mkdir(parents=True, exist_ok=True)
    chosen = options.only or COMBINATIONS
    ok = True
    if not options.together:
        # The loaders of one version share a copy, so they take turns
        versions = [[name for name in COMBINATIONS if name in chosen and name.split('-', 1)[1] == target] for target in VERSIONS]
        with concurrent.futures.ThreadPoolExecutor(options.jobs) as pool:
            ok &= all(list(pool.map(lambda names: all([jartest.attempt(alone, name) for name in names]), versions)))
    if not options.alone:
        names = [name for name in TOGETHER if name in chosen]
        targets = [target for target in VERSIONS if any(name.endswith(f'-{target}') for name in names)]
        if options.no_build or all([jartest.attempt(jartest.build, target) for target in targets]):
            ok &= all([jartest.attempt(together, name) for name in names])
        else:
            ok = False
    sys.exit(0 if ok else 1)


if __name__ == '__main__':
    main()

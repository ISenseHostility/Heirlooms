#!/usr/bin/env python3
"""Tests the finished jars on real servers, installed the way players do it, on every Minecraft version they're for.

    python3 test/jartest.py --accept-eula                            every jar on every version of Minecraft it's for
    python3 test/jartest.py --accept-eula --only fabric-1.20.1       only that loader and version (can be repeated)

On every server it checks that:
  - the self-test passes in a jar that is built like the finished one, and is the same apart from the self-test;
  - a world from the last release (see releases.json) keeps its tools, Keepsakes and heirlooms;
  - the finished jar starts, and a chest is still the same after a restart;
  - a world from Minecraft 1.20.1 keeps them too, on 1.21.1 and on the newest version;
  - the log has no errors or warnings about the mod.

Everything happens in build/jartest/. Needs Java 25 in JAVA_HOME, and Java 17 and 21 next to it. Always uses the newest
loaders and Fabric API.
"""
import argparse
import concurrent.futures
import functools
import json
import os
import re
import shutil
import signal
import socket
import subprocess
import sys
import threading
import time
import zipfile
from pathlib import Path

from servertest import LOADERS, ROOT, VERSIONS, copy_mod

MOD = 'toolheirlooms'
WORK = ROOT / 'build' / 'jartest'
START_TIMEOUT = 10 * 60
CHEST = '0 100 0'
OTHER_CHEST = '2 100 0'
# Forge says this about every mod that was updated since the world was last open
UPDATED = r'The following mods have version differences that were not resolved:\n(?:(?!' + MOD + r' .*MISSING)\w+ \(version \S+ -> \S+\)\n)+Things may not work well\.$'
# NeoForge has another name for the data of mods than Forge 1.20.1 had, and says this about Forge's own data as well
RENAMED = UPDATED + '|Missing data pack mod:' + MOD + '$'


class Problem(Exception):
    pass


def properties(text):
    return dict(line.split('=', 1) for line in text.splitlines() if re.match(r'[\w.]+=', line))


TARGETS = {target: properties((ROOT / 'versions' / f'{target}.properties').read_text()) for target in VERSIONS}
# Every Minecraft version with the target whose jar runs on it
MINECRAFT = {mc.strip(): target for target in VERSIONS for mc in TARGETS[target]['publish_minecraft_versions'].split(',')}
NEWEST = list(MINECRAFT)[-1]
COMBINATIONS = [f'{loader}-{mc}' for mc in MINECRAFT for loader in LOADERS]


def number(version):
    return [int(part) for part in re.findall(r'\d+', version)]


def java(mc):
    """Minecraft's own Java version, from the folder next to JAVA_HOME."""
    version = TARGETS[MINECRAFT[mc]]['java_version']
    homes = [home for home in sorted(Path(os.environ['JAVA_HOME']).resolve().parent.iterdir())
             if re.search(rf'(?<!\d){version}(?!\d)', home.name) and (home / 'bin' / 'java').exists()]
    if not homes:
        raise Problem(f'there is no Java {version} next to JAVA_HOME')
    return homes[0]


def curl(url, file=None):
    """Forge's site refuses Python, so everything goes through curl."""
    for wait in (30, 120, 240, None):
        result = subprocess.run(['curl', '-sSfL', url] + (['-o', str(file)] if file else []), capture_output=True)
        if result.returncode == 0:
            return result.stdout
        if wait is None:
            raise Problem(f'could not download {url}: {result.stderr.decode().strip()}')
        time.sleep(wait)


# ---------------------------------------------------------------------------------------------------------------- Jars

def last_release():
    releases = json.loads((ROOT / 'releases.json').read_text())
    published = [name for name, release in releases.items() if release['status'] == 'published']
    return releases[max(published, key=int)]['commit']


def gradle_build(copy, target, log):
    for jar in copy.glob('*/build/libs/*.jar'):
        jar.unlink()
    with open(log, 'wb') as out:
        code = subprocess.run(['./gradlew', 'build', f'-Pmc={target}', '--console=plain', '--no-daemon'], cwd=copy, stdin=subprocess.DEVNULL,
                              stdout=out, stderr=subprocess.STDOUT, env={**os.environ, 'CI': 'true'}).returncode
    if code:
        raise Problem(f'the build for {target} failed, see {log}')


def collect(copy, to):
    shutil.rmtree(to, ignore_errors=True)
    to.mkdir(parents=True)
    for loader in LOADERS:
        for jar in (copy / loader / 'build' / 'libs').glob(f'{MOD}-*.jar'):
            if not jar.stem.endswith('-sources'):
                shutil.copy2(jar, to / f'{loader}.jar')


def build(target):
    """Builds the finished jars, the ones with the self-test, and the ones of the last release."""
    copy, jars = WORK / 'mod' / target, WORK / 'jars' / target
    commit = last_release()
    old = jars / f'release-{commit}'
    if not old.exists():
        source = WORK / 'mod' / f'{target}-{commit}'
        shutil.rmtree(source, ignore_errors=True)
        source.mkdir(parents=True)
        archive = subprocess.run(['git', 'archive', commit], cwd=ROOT, check=True, capture_output=True).stdout
        subprocess.run(['tar', 'x'], cwd=source, input=archive, check=True)
        copy_mod(copy, source, ())
        gradle_build(copy, target, WORK / f'build-{target}-old.log')
        collect(copy, old)
        shutil.rmtree(source)
    for kind, tests in (('selftest', ('selftest',)), ('finished', ())):
        copy_mod(copy, ROOT, tests)
        gradle_build(copy, target, WORK / f'build-{target}-{kind}.log')
        collect(copy, jars / kind)


def contents(jar):
    with zipfile.ZipFile(jar) as file:
        return {name: file.read(name) for name in file.namelist() if not name.endswith('/')}


def without_selftest(name, data):
    """What the self-test adds to the files with the mixins, taken out again."""
    if not name.endswith('.json') or b'SelfTest' not in data:
        return data

    def clean(value):
        if isinstance(value, dict):
            return {key: clean(item) for key, item in value.items() if 'SelfTest' not in key}
        if isinstance(value, list):
            return [clean(item) for item in value if 'SelfTest' not in str(item)]
        return value
    return clean(json.loads(data))


def check_languages(jar):
    """Every language has the same texts as English, with the same things filled in."""
    texts = {name: json.loads(data) for name, data in contents(jar).items() if re.fullmatch(rf'assets/{MOD}/lang/\w+\.json', name)}
    places = lambda text: sorted(re.findall(r'%(?:\d\$)?[s%]', text))
    english = {key: places(text) for key, text in texts[f'assets/{MOD}/lang/en_us.json'].items()}
    for name, translation in texts.items():
        wrong = [key for key in english.keys() | translation.keys() if key not in english or key not in translation or english[key] != places(translation[key])]
        if wrong:
            raise Problem(f'{name} is not like the English one: {wrong}')


def compare_jars(finished, tested):
    a, b = contents(finished), contents(tested)
    leftovers = [name for name, data in a.items() if 'SelfTest' in name or 'ClientTest' in name or b'SelfTest' in data or b'ClientTest' in data]
    if leftovers:
        raise Problem(f'the finished jar has test code in it: {leftovers}')
    names = {name for name in b if 'SelfTest' not in name and 'TestCompat' not in name}
    if names != set(a):
        raise Problem(f'the jar with the self-test has other files: {sorted(names ^ set(a))}')
    for name in a:
        other = without_selftest(name, b[name])
        if other != (a[name] if isinstance(other, bytes) else json.loads(a[name])):
            raise Problem(f'{name} is not the same in the jar with the self-test')


# ------------------------------------------------------------------------------------------------------------- Servers

@functools.lru_cache(None)
def neoforge_versions():
    return json.loads(curl('https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/neoforge'))['versions']


@functools.lru_cache(None)
def loader_version(loader, mc):
    """The newest loader for this version of Minecraft."""
    if loader == 'fabric':
        return next(v['version'] for v in json.loads(curl('https://meta.fabricmc.net/v2/versions/loader')) if v['stable'])
    if loader == 'forge':
        return json.loads(curl('https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json'))['promos'][f'{mc}-latest']
    if mc == '1.20.1':
        return TARGETS[mc]['legacy_neoforge_version']
    prefix = mc[2:] if mc.startswith('1.') else mc if mc.count('.') == 2 else f'{mc}.0'
    return max((v for v in neoforge_versions() if v.startswith(f'{prefix}.')), key=number)


@functools.lru_cache(None)
def fabric_api(mc):
    query = f'https://api.modrinth.com/v2/project/fabric-api/version?loaders=%5B%22fabric%22%5D&game_versions=%5B%22{mc}%22%5D'
    newest = max(json.loads(curl(query)), key=lambda version: version['date_published'])
    return next(file for file in newest['files'] if file['primary'])


def install(loader, mc):
    """Installs a server like a player would. Returns its folder, which has the loader's version in its name."""
    version = loader_version(loader, mc)
    server = WORK / 'servers' / f'{loader}-{mc}-{version}'
    done = server / 'installed'
    if done.exists():
        return server
    shutil.rmtree(server, ignore_errors=True)
    server.mkdir(parents=True)
    if loader == 'fabric':
        installer = json.loads(curl('https://meta.fabricmc.net/v2/versions/installer'))[0]['url']
        arguments = ['server', '-mcversion', mc, '-loader', version, '-downloadMinecraft', '-dir', '.']
    elif loader == 'forge':
        installer = f'https://maven.minecraftforge.net/net/minecraftforge/forge/{mc}-{version}/forge-{mc}-{version}-installer.jar'
        arguments = ['--installServer', '.']
    else:
        project = 'forge' if mc == '1.20.1' else 'neoforge'
        installer = f'https://maven.neoforged.net/releases/net/neoforged/{project}/{version}/{project}-{version}-installer.jar'
        arguments = ['--installServer', '.']
    curl(installer, server / 'installer.jar')
    for wait in (60, 120, 240, None):
        with open(server / 'install.log', 'wb') as out:
            code = subprocess.run([str(java(mc) / 'bin' / 'java'), '-jar', 'installer.jar', *arguments], cwd=server, stdout=out,
                                  stderr=subprocess.STDOUT).returncode
        if code == 0:
            break
        if wait is None:
            raise Problem(f"could not install the server, see {server / 'install.log'}")
        time.sleep(wait)
    (server / 'user_jvm_args.txt').write_text('-Xmx2G\n')
    if loader == 'fabric':
        curl(fabric_api(mc)['url'], server / 'fabric-api.jar')
    done.write_text(version)
    return server


class Server:
    """A running server. Commands go to its console, and the answers come from its log."""

    def __init__(self, folder, loader, mc, jar, log, world=None):
        self.folder, self.log = folder, log
        self.lines, self.changed = [], threading.Condition()
        shutil.rmtree(folder / 'mods', ignore_errors=True)
        (folder / 'mods').mkdir()
        if jar:
            shutil.copy2(jar, folder / 'mods' / f'{MOD}.jar')
        if loader == 'fabric':
            shutil.copy2(folder / 'fabric-api.jar', folder / 'mods')
        if world != 'keep':
            shutil.rmtree(folder / 'world', ignore_errors=True)
            if world:
                shutil.copytree(world, folder / 'world')
        (folder / 'selftest.log').unlink(missing_ok=True)
        with socket.socket() as s:
            s.bind(('127.0.0.1', 0))
            self.port = s.getsockname()[1]
        (folder / 'eula.txt').write_text('eula=true\n')
        (folder / 'server.properties').write_text(
            'online-mode=false\nwhite-list=false\nlevel-type=minecraft\\:flat\nspawn-protection=0\nmax-tick-time=-1\nview-distance=4\ndifficulty=normal\n'
            f'spawn-monsters=false\nsync-chunk-writes=false\nserver-ip=127.0.0.1\nserver-port={self.port}\n')
        home = java(mc)
        command = [str(home / 'bin' / 'java'), '-Xmx2G', '-jar', 'fabric-server-launch.jar', 'nogui'] if loader == 'fabric' else ['bash', 'run.sh', 'nogui']
        self.process = subprocess.Popen(command, cwd=folder, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                        env={**os.environ, 'JAVA_HOME': str(home), 'PATH': f"{home / 'bin'}:{os.environ['PATH']}"},
                                        start_new_session=True)
        threading.Thread(target=self.read, daemon=True).start()

    def read(self):
        with open(self.log, 'w', encoding='utf-8') as out:
            for raw in self.process.stdout:
                line = re.sub(r'\x1b\[[0-9;?]*[a-zA-Z]', '', raw.decode('utf-8', 'replace')).rstrip()
                out.write(line + '\n')
                out.flush()
                with self.changed:
                    self.lines.append(line)
                    self.changed.notify_all()
        with self.changed:
            self.lines.append(None)
            self.changed.notify_all()

    def wait(self, pattern, start=0, timeout=START_TIMEOUT):
        """The first line that fits, from the given one on."""
        deadline = time.time() + timeout
        with self.changed:
            while True:
                for line in self.lines[start:]:
                    match = line is not None and re.search(pattern, line)
                    if match:
                        return match
                start = len(self.lines)
                if self.lines and self.lines[-1] is None:
                    raise Problem(f'the server stopped, see {self.log}')
                if not self.changed.wait(max(0, deadline - time.time())):
                    raise Problem(f'the server never said "{pattern}", see {self.log}')

    def ready(self):
        self.wait(r'Done \([\d.,]+s\)!')
        return self

    def command(self, command, answer):
        start = len(self.lines)
        self.process.stdin.write(f'{command}\n'.encode())
        self.process.stdin.flush()
        return self.wait(answer, start, 120)

    def command_when_loaded(self, command, answer):
        """The same for a command about a place that the server may still be loading."""
        deadline = time.time() + START_TIMEOUT
        while True:
            found = self.command(command, f'{answer}|position is not loaded')
            if 'not loaded' not in found[0]:
                return found
            if time.time() > deadline:
                raise Problem(f'the server never loaded the place for "{command}"')
            time.sleep(0.5)

    def stop(self):
        self.command('stop', r'Stopping (the )?server')
        self.process.wait(START_TIMEOUT)

    def kill(self):
        try:
            os.killpg(self.process.pid, signal.SIGKILL)
        except ProcessLookupError:
            pass
        self.process.wait()

    def __enter__(self):
        return self

    def __exit__(self, *_):
        self.kill()


def check_log(log, ignore=None):
    """Errors and warnings about the mod, stack traces included."""
    entries = []
    for line in Path(log).read_text(encoding='utf-8').splitlines():
        # Forge adds every mod with a mixin in a class to every stack trace that goes through that class
        line = re.sub(r'(\tat .*?) \{[^{}]*\}$|^\s+PLUGIN: .*', r'\1', line)
        if re.match(r'\[', line) or not entries:
            entries.append(line)
        else:
            entries[-1] += '\n' + line
    bad = [entry for entry in entries if re.search(r'WARN|ERROR|FATAL', entry.split('\n')[0]) and re.search(MOD, entry, re.IGNORECASE)
           and not (ignore and re.search(ignore, entry))]
    if bad:
        raise Problem(f'{len(bad)} errors or warnings in {log}, such as: {bad[0][:300]}')


# --------------------------------------------------------------------------------------------------------------- Chest

def parse(text):
    """Reads what the game prints for NBT."""
    tokens = re.compile(r'''\s*("(?:[^"\\]|\\.)*"|'(?:[^'\\]|\\.)*'|\[[BIL];|[{}\[\],:]|[^\s{}\[\],:"']+)''').finditer(text)
    token = lambda: next(tokens)[1]

    def value(first):
        if first == '{':
            result, key = {}, token()
            while key != '}':
                if key == ',':
                    key = token()
                token()  # the colon
                result[key[1:-1] if key[0] in '"\'' else key] = value(token())
                key = token()
            return result
        if first[0] == '[':
            result, item = [], token()
            while item != ']':
                if item != ',':
                    result.append(value(item))
                item = token()
            return result
        if first[0] in '"\'':
            return re.sub(r'\\(.)', r'\1', first[1:-1])
        numeric = re.fullmatch(r'(-?[\d.]+(?:E-?\d+)?)[bslfdBSLFD]?', first)
        return first if not numeric else float(numeric[1]) if '.' in numeric[1] else int(numeric[1])
    return value(token())


def snbt(value):
    if isinstance(value, dict):
        return '{' + ','.join(f'"{key}":{snbt(item)}' for key, item in value.items()) + '}'
    if isinstance(value, list):
        return '[' + ','.join(map(snbt, value)) + ']'
    return json.dumps(value) if isinstance(value, str) else str(value)


def memory(subject, name, count):
    return {'subject': subject, 'id': name if ':' in name else f'minecraft:{name}', 'count': count}


def named(memory, name):
    return {**memory, 'name': name}


def chest_items(mc, scale):
    """Used tools, Keepsakes of every kind, and heirlooms of the 2nd and the 5th generation. The scale makes every chest different."""
    block = lambda name, count: memory('block', name, count * scale)
    mob = lambda name, count: memory('mob', name, count * scale)
    favorites = {'pickaxe': block('deepslate', 812), 'axe': block('oak_log', 64), 'shovel': block('sand', 300), 'hoe': block('wheat', 91),
                 'sword': mob('zombie', 44)}
    items = []
    tools = [*favorites] + ['spear'] * (number(mc) >= [26, 1])
    favorites['spear'] = mob('skeleton', 12)
    for kind in tools:
        items.append((f'iron_{kind}', 5 * scale, {'usage': [favorites[kind], memory(favorites[kind]['subject'], 'gone:thing', 3)]}))
    for kind in favorites:
        items.append((f'{MOD}:keepsake', 0, {'lineage': [favorites[kind]], 'tool_kind': kind}))
    family = [block('stone', 2031), block('stone', 1988), block('gone:ore', 7), block('diamond_ore', 3)]
    items.append((f'{MOD}:keepsake', 0, {'lineage': family, 'tool_kind': 'pickaxe'}))
    for kind in ('pickaxe', 'hoe', 'sword'):
        items.append((f'diamond_{kind}', 0, {'lineage': [favorites[kind]]}))
        items.append((f'diamond_{kind}', 9, {'lineage': [favorites[kind]] * 2 + family[2:], 'usage': [favorites[kind]]}))
    # Names exist since release 4. Releases before that only keep them on 1.20.1, where nothing reads the data of an item until it's used.
    if scale > 1 or number(mc) < [1, 20, 5]:
        items.append((f'{MOD}:keepsake', 0, {'lineage': [named(favorites['pickaxe'], 'Old Faithful')], 'tool_kind': 'pickaxe'}))
        items.append(('diamond_axe', 0, {'lineage': [favorites['axe'], named(favorites['axe'], 'Chop "Chop" Sue')]}))
    items.append(('golden_pickaxe', 0, {'lineage': [block('chain', 40)], 'usage': [block('chain', 6)]}))
    return items


def renamed(value):
    """Chains have another id since Minecraft 1.21.9."""
    return json.loads(json.dumps(value).replace('"minecraft:chain"', '"minecraft:iron_chain"'))


def fill_chest(server, mc, chest, scale):
    server.command('forceload add 0 0', r'[Mm]arked|[Ff]orce')
    server.command_when_loaded(f'setblock {chest} minecraft:chest', r'Changed the block')
    for slot, (item, damage, data) in enumerate(chest_items(mc, scale)):
        names = {f'{MOD}:{key}': value for key, value in data.items()}
        if number(mc) < [1, 20, 5]:
            extra = snbt({**({'Damage': damage} if damage else {}), **names})
        else:
            extra = '[' + ','.join(f'{key}={snbt(value)}' for key, value in {**({'minecraft:damage': damage} if damage else {}), **names}.items()) + ']'
        server.command(f'item replace block {chest} container.{slot} with {item}{extra}', r'Replaced (a|1) slot')


def check_chest(server, mc, chest, scale, made_in):
    """Whether everything in the chest is still what fill_chest put in."""
    server.command('forceload add 0 0', r'[Mm]arked|[Ff]orce|[Nn]o chunks')
    found = parse(server.command_when_loaded(f'data get block {chest} Items', r'has the following block data: (.*)')[1])
    expected = chest_items(made_in, scale)
    if number(mc) >= [26, 1]:
        expected = renamed(expected)
    if len(found) != len(expected):
        raise Problem(f'the chest has {len(found)} items instead of {len(expected)}')
    for slot, (item, damage, data) in enumerate(expected):
        stack = next(stack for stack in found if stack['Slot'] == slot)
        saved = dict(stack.get('tag') or stack.get('components') or {})
        wear = saved.pop('Damage', saved.pop('minecraft:damage', 0))
        if (stack['id'], wear) != (item if ':' in item else f'minecraft:{item}', damage) or saved != {f'{MOD}:{key}': value for key, value in data.items()}:
            raise Problem(f'the {item} in slot {slot} should have {data}, but it is {stack}')


# --------------------------------------------------------------------------------------------------------------- Tests

worlds = threading.Lock()


def jar_for(loader, mc, kind):
    # NeoForge runs the jar for Forge on 1.20.1
    return WORK / 'jars' / MINECRAFT[mc] / kind / f"{'forge' if (loader, mc) == ('neoforge', '1.20.1') else loader}.jar"


def old_world(loader, mc):
    """A world with a chest, made by the last release."""
    commit = last_release()
    world = WORK / 'worlds' / f'{loader}-{mc}-{commit}'
    if not world.exists():
        folder = install(loader, mc)
        with Server(folder, loader, mc, jar_for(loader, mc, f'release-{commit}'), WORK / f'{loader}-{mc}-old.log') as server:
            server.ready()
            fill_chest(server, mc, CHEST, 1)
            server.stop()
        shutil.copytree(folder / 'world', world)
    return world


def test(combination):
    loader, mc = combination.split('-', 1)
    passed = []
    folder = install(loader, mc)
    log = lambda name: WORK / f'{combination}-{name}.log'

    compare_jars(jar_for(loader, mc, 'finished'), jar_for(loader, mc, 'selftest'))
    passed.append('same jar')
    check_languages(jar_for(loader, mc, 'finished'))
    passed.append('languages')
    with Server(folder, loader, mc, jar_for(loader, mc, 'selftest'), log('selftest')) as server:
        server.process.wait(START_TIMEOUT)
    results = (folder / 'selftest.log').read_text(encoding='utf-8') if (folder / 'selftest.log').exists() else ''
    done = re.search(r'^DONE passed=(\d+) failed=0$', results, re.MULTILINE)
    if not done:
        raise Problem('; '.join(re.findall(r'^FAIL (.*)', results, re.MULTILINE)) or f"the self-test never finished, see {log('selftest')}")
    check_log(log('selftest'))
    passed.append(f'{done[1]} checks')

    world = old_world(loader, mc)
    finished = jar_for(loader, mc, 'finished')
    with Server(folder, loader, mc, finished, log('update'), world) as server:
        server.ready()
        check_chest(server, mc, CHEST, 1, mc)
        fill_chest(server, mc, OTHER_CHEST, 2)
        server.stop()
    check_log(log('update'), UPDATED)
    passed.append('last release')
    with Server(folder, loader, mc, finished, log('restart'), 'keep') as server:
        server.ready()
        check_chest(server, mc, CHEST, 1, mc)
        check_chest(server, mc, OTHER_CHEST, 2, mc)
        server.stop()
    check_log(log('restart'))
    passed.append('restart')

    if mc in ('1.21.1', NEWEST):
        with worlds:
            world = old_world(loader, '1.20.1')
        with Server(folder, loader, mc, finished, log('from-1.20.1'), world) as server:
            server.ready()
            check_chest(server, mc, CHEST, 1, '1.20.1')
            # Newer versions first look whether there is such a recipe, and then for players
            server.command(f'recipe take @a {MOD}:pass_on', r'No player was found')
            server.stop()
        check_log(log('from-1.20.1'), RENAMED)
        passed.append('from 1.20.1')
    return ', '.join(passed)


def attempt(function, name):
    started, ok = time.time(), True
    try:
        result = function(name)
    except Exception as problem:
        ok, result = False, problem if isinstance(problem, Problem) else repr(problem)
    if result or not ok:
        print(f"{'ok  ' if ok else 'FAIL'} {name:16} {time.time() - started:4.0f}s  {result}", flush=True)
    return ok


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--accept-eula', action='store_true', help='you accept https://aka.ms/MinecraftEULA for the servers it starts')
    parser.add_argument('--only', action='append', choices=COMBINATIONS, metavar='LOADER-VERSION', help='only this one, such as forge-26.1.2')
    parser.add_argument('--no-build', action='store_true', help='test the jars from the last time again')
    parser.add_argument('--jobs', type=int, default=2, help='how many builds or servers to run at once (default: 2)')
    options = parser.parse_args()
    if not options.accept_eula:
        parser.error('Minecraft servers only start with --accept-eula, see https://aka.ms/MinecraftEULA')
    WORK.mkdir(parents=True, exist_ok=True)
    combinations = [name for name in COMBINATIONS if name in (options.only or COMBINATIONS)]
    versions = {name.split('-', 1)[1] for name in combinations}
    if versions & {'1.21.1', NEWEST}:
        versions.add('1.20.1')
    with concurrent.futures.ThreadPoolExecutor(options.jobs) as pool:
        if not options.no_build and not all(pool.map(lambda target: attempt(build, target), sorted({MINECRAFT[mc] for mc in versions}, key=number))):
            sys.exit(1)
        sys.exit(0 if all(list(pool.map(lambda name: attempt(test, name), combinations))) else 1)


if __name__ == '__main__':
    main()

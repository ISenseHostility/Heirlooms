#!/usr/bin/env python3
"""Tests the mod on real Minecraft servers, by adding test/selftest to a copy of the mod.

    python3 test/servertest.py --accept-eula                         every version and loader, a few minutes per version
    python3 test/servertest.py --accept-eula --mc 1.20.1             only that version (can be repeated)
    python3 test/servertest.py --accept-eula --loader forge          only that loader (can be repeated)

Everything happens in build/servertest/<version>/. The first run downloads and prepares every version, which takes much
longer. Needs Java 25 in JAVA_HOME; Gradle finds or downloads the Java that older versions need.
"""
import argparse
import concurrent.futures
import json
import os
import re
import shutil
import signal
import socket
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LOADERS = ['fabric', 'forge', 'neoforge']
VERSIONS = sorted((p.stem for p in (ROOT / 'versions').glob('*.properties')), key=lambda v: [int(n) for n in v.split('.')])
# The first run prepares Minecraft, which can take a while
TIMEOUT = 30 * 60


def copy_mod(copy, mod=ROOT, tests=('selftest',)):
    """Copies the mod and adds the self-test to the copy. Keeps the copy's build caches, so the next run is faster."""
    skip = {'.git', '.idea', 'build', 'runs', 'test', 'branding', '.gradle'}
    for source in mod.iterdir():
        if source.name in skip:
            continue
        if source.is_file():
            copy.mkdir(parents=True, exist_ok=True)
            shutil.copy2(source, copy / source.name)
        else:
            shutil.rmtree(copy / source.name / 'src', ignore_errors=True)
            shutil.copytree(source, copy / source.name, ignore=lambda _, names: skip & set(names), dirs_exist_ok=True)
    for test in tests:
        shutil.copytree(ROOT / 'test' / test, copy / 'common' / 'src', dirs_exist_ok=True)
    if 'selftest' in tests:
        add_mixins(copy, 'mixins', ['SelfTestAccess', 'SelfTestMixin'])


def add_mixins(copy, side, names):
    for config in (copy / 'common' / 'src').glob('*/resources/*.mixins.json'):
        mixins = json.loads(config.read_text())
        mixins[side] += names
        config.write_text(json.dumps(mixins))


def run_server(copy, mc, loader, log):
    """Returns how many checks passed, or what went wrong."""
    # 1.20.1 has no NeoForge jar of its own: NeoForge runs the one for Forge there
    legacy = mc == '1.20.1' and loader == 'neoforge'
    project = 'forge' if legacy else loader
    run = copy / project / 'runs' / 'server'
    shutil.rmtree(run, ignore_errors=True)
    run.mkdir(parents=True)
    with socket.socket() as s:
        s.bind(('127.0.0.1', 0))
        port = s.getsockname()[1]
    (run / 'eula.txt').write_text('eula=true\n')
    (run / 'server.properties').write_text('online-mode=false\nlevel-type=minecraft\\:flat\nspawn-protection=0\nmax-tick-time=-1\n'
                                           f'view-distance=4\nsync-chunk-writes=false\nserver-ip=127.0.0.1\nserver-port={port}\n')
    command = ['./gradlew', f':{project}:runServer', f'-Pmc={mc}', '--console=plain', '--no-daemon'] + ['-Plegacy_neoforge'] * legacy
    with open(log, 'wb') as out:
        # CI makes the NeoForge plugin skip decompiling Minecraft, which takes long and needs a lot of memory
        process = subprocess.Popen(command, cwd=copy, stdin=subprocess.DEVNULL, stdout=out, stderr=subprocess.STDOUT,
                                   env={**os.environ, 'CI': 'true'}, start_new_session=True)
        try:
            process.wait(TIMEOUT)
        except subprocess.TimeoutExpired:
            pass
        finally:
            try:
                os.killpg(process.pid, signal.SIGKILL)
            except ProcessLookupError:
                pass
    results = run / 'selftest.log'
    text = results.read_text(encoding='utf-8') if results.exists() else ''
    problems = re.findall(r'^FAIL (.*)', text, re.MULTILINE)
    done = re.search(r'^DONE passed=(\d+) failed=0$', text, re.MULTILINE)
    if not done and not problems:
        problems = [f'the self-test never finished, see {log}']
    return problems, done and int(done[1])


def test(work, mc, loaders):
    """The loaders of one version share a copy, so they take turns."""
    copy_mod(work / mc)
    ok = True
    for loader in loaders:
        started = time.time()
        problems, passed = run_server(work / mc, mc, loader, work / f'{mc}-{loader}.log')
        ok &= not problems
        print(f"{'FAIL' if problems else 'ok  '} {mc:7} {loader:9} {time.time() - started:4.0f}s  {'; '.join(problems) or f'{passed} checks'}", flush=True)
    return ok


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--accept-eula', action='store_true', help='you accept https://aka.ms/MinecraftEULA for the servers it starts')
    parser.add_argument('--mc', action='append', choices=VERSIONS, help='only this Minecraft version')
    parser.add_argument('--loader', action='append', choices=LOADERS, help='only this loader')
    parser.add_argument('--jobs', type=int, help='how many versions to test at once (default: one per 6 GB of memory)')
    parser.add_argument('--work', type=Path, default=ROOT / 'build' / 'servertest', help='where to put the copies of the mod')
    options = parser.parse_args()
    if not options.accept_eula:
        parser.error('Minecraft servers only start with --accept-eula, see https://aka.ms/MinecraftEULA')
    memory = os.sysconf('SC_PAGE_SIZE') * os.sysconf('SC_PHYS_PAGES') / 1024 ** 3
    with concurrent.futures.ThreadPoolExecutor(options.jobs or max(1, int(memory / 6))) as pool:
        results = pool.map(lambda mc: test(options.work, mc, options.loader or LOADERS), options.mc or VERSIONS)
        sys.exit(0 if all(list(results)) else 1)


if __name__ == '__main__':
    main()

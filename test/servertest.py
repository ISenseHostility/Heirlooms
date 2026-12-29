#!/usr/bin/env python3
"""Tests the mod on a real Minecraft server for every loader, by adding test/selftest to a copy of the mod.

    python3 test/servertest.py --accept-eula                    every loader, about 2 minutes once it's all downloaded
    python3 test/servertest.py --accept-eula --loader forge     only that one

Everything happens in build/servertest/, and each loader's output is in its test.log. Needs Java 25 in JAVA_HOME.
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
WORK = ROOT / 'build' / 'servertest'
LOADERS = ['fabric', 'forge', 'neoforge']
PACKAGE = Path('common/src/main/java/tech/jarno/toolheirlooms')
# The first run prepares Minecraft, which can take a while
TIMEOUT = 20 * 60


def copy_mod(loader):
    """Copies the mod and adds the self-test to the copy. Keeps the copy's build caches, so the next run is faster."""
    copy = WORK / loader / 'mod'
    skip = {'.git', '.idea', 'build', 'runs', 'test', '.gradle'}
    for source in ROOT.iterdir():
        if source.name in skip:
            continue
        if source.is_file():
            copy.mkdir(parents=True, exist_ok=True)
            shutil.copy2(source, copy / source.name)
        else:
            shutil.rmtree(copy / source.name / 'src', ignore_errors=True)
            shutil.copytree(source, copy / source.name, ignore=lambda _, names: skip & set(names), dirs_exist_ok=True)
    shutil.copy2(ROOT / 'test/selftest/SelfTest.java', copy / PACKAGE / 'heirloom')
    shutil.copy2(ROOT / 'test/selftest/SelfTestMixin.java', copy / PACKAGE / 'mixin')
    config = copy / 'common/src/main/resources/toolheirlooms.mixins.json'
    mixins = json.loads(config.read_text())
    mixins['mixins'].append('SelfTestMixin')
    config.write_text(json.dumps(mixins))
    return copy


def test(loader):
    started = time.time()
    copy = copy_mod(loader)
    run = copy / loader / 'runs' / 'server'
    shutil.rmtree(run, ignore_errors=True)
    run.mkdir(parents=True)
    with socket.socket() as s:
        s.bind(('127.0.0.1', 0))
        port = s.getsockname()[1]
    (run / 'eula.txt').write_text('eula=true\n')
    (run / 'server.properties').write_text('online-mode=false\nlevel-type=minecraft\\:flat\nspawn-protection=0\nmax-tick-time=-1\n'
                                           f'view-distance=4\nsync-chunk-writes=false\nserver-ip=127.0.0.1\nserver-port={port}\n')
    log = WORK / loader / 'test.log'
    with open(log, 'wb') as out:
        # CI makes the NeoForge plugin skip decompiling Minecraft, which takes long and needs a lot of memory
        process = subprocess.Popen(['./gradlew', f':{loader}:runServer', '--console=plain', '--no-daemon'], cwd=copy, stdin=subprocess.DEVNULL,
                                   stdout=out, stderr=subprocess.STDOUT, env={**os.environ, 'CI': 'true'}, start_new_session=True)
        try:
            process.wait(TIMEOUT)
        except subprocess.TimeoutExpired:
            pass
        finally:
            try:
                os.killpg(process.pid, signal.SIGKILL)
            except ProcessLookupError:
                pass
    text = log.read_text(encoding='utf-8', errors='replace')
    problems = re.findall(r'\[SELFTEST\] FAIL (.*)', text)
    done = re.search(r'\[SELFTEST\] DONE passed=(\d+) failed=0\b', text)
    if not done and not problems:
        problems = ['the self-test never finished, see ' + str(log.relative_to(ROOT))]
    print(f"{'FAIL' if problems else 'ok  '} {loader:9} {time.time() - started:4.0f}s  {'; '.join(problems) or done[1] + ' checks'}", flush=True)
    return not problems


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--accept-eula', action='store_true', help='you accept https://aka.ms/MinecraftEULA for the servers it starts')
    parser.add_argument('--loader', action='append', choices=LOADERS, help='only this loader (can be repeated)')
    parser.add_argument('--jobs', type=int, help='how many loaders to test at once (default: one per 5 GB of memory)')
    options = parser.parse_args()
    if not options.accept_eula:
        parser.error('Minecraft servers only start with --accept-eula, see https://aka.ms/MinecraftEULA')
    memory = os.sysconf('SC_PAGE_SIZE') * os.sysconf('SC_PHYS_PAGES') / 1024 ** 3
    with concurrent.futures.ThreadPoolExecutor(options.jobs or max(1, int(memory / 5))) as pool:
        sys.exit(0 if all(list(pool.map(test, options.loader or LOADERS))) else 1)


if __name__ == '__main__':
    main()

import os
import runpy
import shutil
import subprocess
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
MODULE = ROOT / 'yudao-module-haiyu'
HELPER = ROOT / 'yudao-module-haiyu-mini/scripts/test_mysql.py'


def prepare(args, env):
    port = env['MINI_MYSQL_TEST_PORT']
    if int(port) <= 1024 or int(port) == 3306 or '-P' + port not in args:
        raise RuntimeError('Refusing a non-test endpoint')
    fixture = MODULE / 'src/test/resources/phase02/mysql.sql'
    sql = b'CREATE DATABASE haiyu_store_test CHARACTER SET utf8mb4; USE haiyu_store_test;\n'
    schema = (ROOT.parent / 'haiyu_travel_init.sql').read_text(encoding='utf8')
    begin = schema.index('CREATE TABLE IF NOT EXISTS fin_fund_ledger (')
    sql += schema[begin:schema.index(';', begin) + 1].encode('utf8')
    subprocess.run(['mysql', *args, '--default-character-set=utf8mb4'],
                   input=sql + fixture.read_bytes(), env=env, check=True)


def verify(args, env):
    prepare(args, env)
    selected = ('StoreMysqlTest,StoreServiceTest,WorkspaceServiceTest,OperationsDataSetsTest,'
                'CommerceAccessConfigurationTest,PlatformAccessConfigurationTest,RentalPricingTest,ProviderAccountServiceTest,'
                'ArchitectureTest,MiniRentalTest,MiniAdapterTest')
    options = [shutil.which('mvn'), '-o', '-pl', 'yudao-server', '-am', 'test',
               '-Dtest=' + selected, '-Dsurefire.failIfNoSpecifiedTests=false', '-DskipTests=false']
    env['HAIYU_STORE_TEST_PORT'] = env['MINI_MYSQL_TEST_PORT']
    env.pop('MINI_MYSQL_TEST_PORT', None)
    subprocess.run(options, env=env, cwd=ROOT, check=True)


if __name__ == '__main__':
    with tempfile.TemporaryDirectory(prefix='haiyu-store-') as directory:
        runpy.run_path(str(HELPER))['run'](directory, verify)

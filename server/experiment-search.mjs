import { execFile } from 'node:child_process';
import { existsSync, mkdtempSync, readdirSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { delimiter, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('../', import.meta.url));
const dataset = join(root, 'experiment-data', 'dataset-B.json');
const sources = join(root, 'src', 'alor');
const bridge = join(root, 'web-bridge', 'alor', 'WebSearch.java');
let compilation;
let running = 0;

function javaCommand(name) {
  const executable = process.platform === 'win32' ? name + '.exe' : name;
  if (process.env.JAVA_HOME) return join(process.env.JAVA_HOME, 'bin', executable);
  if (process.platform === 'win32') {
    const bin = (process.env.PATH ?? '').split(delimiter).find((directory) => directory &&
      existsSync(join(directory, '..', 'release')) && existsSync(join(directory, 'javac.exe')));
    if (bin) return join(bin, executable);
  }
  return executable;
}

function run(command, args, input) {
  return new Promise((resolve, reject) => {
    const child = execFile(javaCommand(command), args, {
      encoding: 'utf8', timeout: 30_000, maxBuffer: 2 * 1024 * 1024, windowsHide: true,
    }, (error, stdout, stderr) => {
      if (error?.code === 'ENOENT') return reject(error);
      if (error) return reject(new Error(command + (error.killed ? ' timed out' : ' failed') + (stderr ? ': ' + stderr.trim().slice(0, 800) : '')));
      resolve(stdout);
    });
    child.stdin.on('error', reject);
    child.stdin.end(input);
  });
}

function compiledClasses() {
  if (compilation) return compilation;
  const directory = mkdtempSync(join(tmpdir(), 'janghako-java-'));
  const cleanup = () => rmSync(directory, { recursive: true, force: true });
  process.once('exit', cleanup);
  compilation = run('javac', ['-encoding', 'UTF-8', '--release', '11', '-d', directory, bridge,
    ...readdirSync(sources).filter((name) => name.endsWith('.java')).map((name) => join(sources, name)),
  ]).then(() => directory).catch((error) => {
    compilation = undefined;
    process.off('exit', cleanup);
    cleanup();
    throw error;
  });
  return compilation;
}

export class SearchBusyError extends Error {}

export async function searchExperiment(profile) {
  if (running >= 2) throw new SearchBusyError('Search capacity reached');
  running++;
  try {
    const classes = await compiledClasses();
    const output = await run('java', ['-Xmx384m', '-cp', classes, 'alor.WebSearch', dataset], JSON.stringify(profile) + '\n');
    const [total, ...lines] = output.trimEnd().split(/\r?\n/);
    const searchedCount = Number(total);
    const matches = new Map();
    if (!/^\d+$/.test(total) || lines.length > searchedCount) throw new Error('Invalid Java search result');
    for (const line of lines) {
      const [id, ...options] = line.split('\t');
      if (!/^dongguk:\d+$/.test(id) || matches.has(id.slice(8))) throw new Error('Invalid Java notice ID');
      matches.set(id.slice(8), options);
    }
    return { searchedCount, matches };
  } finally {
    running--;
  }
}

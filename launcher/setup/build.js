'use strict';
/*
 * Builds Flower's own installer (setup/*.cs) around the one electron-builder made, under the same file name, and
 * points latest.yml at it so updates use it too. Runs after electron-builder: npm run dist.
 * The compiler is the one that comes with Windows; for looking at the window on Linux, Mono's works as well.
 */
const fs = require('fs'), path = require('path'), crypto = require('crypto'), { execFileSync } = require('child_process');
const here = __dirname, app = path.join(here, '..'), dist = path.join(app, 'dist'), pkg = require('../package.json');
const win = process.platform === 'win32', name = pkg.build.productName, final = `Flower-Client-Setup-${pkg.version}.exe`;
const size = (d) => fs.readdirSync(d, { withFileTypes: true }).reduce((n, e) => n + (e.isDirectory() ? size(path.join(d, e.name)) : fs.statSync(path.join(d, e.name)).size), 0);

const work = path.join(dist, 'setup-build'); fs.rmSync(work, { recursive: true, force: true }); fs.mkdirSync(work, { recursive: true });
const engine = path.join(work, 'engine.exe'); fs.renameSync(path.join(dist, final), engine);
const total = size(path.join(dist, 'win-unpacked'));
const numbers = pkg.version.split('-')[0] + '.0';
fs.writeFileSync(path.join(work, 'Info.cs'), `using System.Reflection;
[assembly: AssemblyTitle("Flower Client Setup")] [assembly: AssemblyProduct(${JSON.stringify(name)})] [assembly: AssemblyCompany("Flower Client")]
[assembly: AssemblyDescription("Installs Flower Client")] [assembly: AssemblyVersion("${numbers}")] [assembly: AssemblyFileVersion("${numbers}")]
static class Info { public const string Name = ${JSON.stringify(name)}, Exe = ${JSON.stringify(name + '.exe')}, Version = "${pkg.version}"; public const long Size = ${total}L; }
`);
const csc = win ? path.join(process.env.WINDIR, 'Microsoft.NET', 'Framework64', 'v4.0.30319', 'csc.exe') : 'mcs';
const res = { 'engine.exe': engine, 'ui.ttf': path.join(here, 'ui.ttf'), 'bold.ttf': path.join(here, 'bold.ttf'), 'word.txt': path.join(here, 'word.txt'), 'icon.ico': path.join(app, 'build', 'installer.ico') };
const out = path.join(dist, final);
execFileSync(csc, ['-nologo', '-target:winexe', '-optimize+', ...(win ? ['-platform:anycpu', `-win32manifest:${path.join(here, 'app.manifest')}`] : []), `-win32icon:${res['icon.ico']}`, `-out:${out}`,
  '-r:System.dll', '-r:System.Core.dll', '-r:System.Drawing.dll', '-r:System.Windows.Forms.dll', ...Object.entries(res).map(([n, f]) => `-resource:${f},${n}`),
  ...['Program.cs', 'Window.cs', 'Engine.cs', 'Bloom.cs'].map((f) => path.join(here, f)), path.join(work, 'Info.cs')], { stdio: 'inherit' });
if (!process.argv.includes('--keep')) fs.rmSync(work, { recursive: true, force: true });

// what updates check: the new file's size and fingerprint. The old block map describes the inner file, so it goes.
fs.rmSync(path.join(dist, final + '.blockmap'), { force: true });
const bytes = fs.statSync(out).size, sum = crypto.createHash('sha512').update(fs.readFileSync(out)).digest('base64');
fs.writeFileSync(path.join(dist, 'latest.yml'), `version: ${pkg.version}\nfiles:\n  - url: ${final}\n    sha512: ${sum}\n    size: ${bytes}\npath: ${final}\nsha512: ${sum}\nreleaseDate: '${new Date().toISOString()}'\n`);
console.log(`${final}: ${(bytes / 1e6).toFixed(1)} MB, installs ${(total / 1e6).toFixed(0)} MB`);

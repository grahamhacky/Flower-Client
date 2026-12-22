'use strict';
const os = require('os');
const { execFile } = require('child_process');

function cpuInfo() {
  const cpus = os.cpus() || [];
  const model = ((cpus[0] && cpus[0].model) || 'Unknown CPU').replace(/\(R\)|\(TM\)|CPU|@.*$/g, '').replace(/\s+/g, ' ').trim();
  return { model, threads: cpus.length || 1 };
}

/** Best-effort GPU name per platform. Resolves '' on any failure. */
function gpuName() {
  return new Promise((resolve) => {
    let cmd, args;
    if (process.platform === 'win32') {
      cmd = 'powershell';
      args = ['-NoProfile', '-Command', '(Get-CimInstance Win32_VideoController | Select-Object -ExpandProperty Name) -join ";"'];
    } else if (process.platform === 'darwin') {
      cmd = 'system_profiler'; args = ['SPDisplaysDataType'];
    } else {
      cmd = 'sh'; args = ['-c', 'lspci 2>/dev/null | grep -i "vga\\|3d\\|display"'];
    }
    try {
      execFile(cmd, args, { timeout: 5000 }, (e, stdout) => {
        if (e || !stdout) return resolve('');
        let name = stdout.trim();
        if (process.platform === 'darwin') { const m = stdout.match(/Chipset Model:\s*(.+)/); name = m ? m[1].trim() : ''; }
        else if (process.platform !== 'win32') { const m = stdout.match(/:\s*([^:]+)$/m); name = m ? m[1].trim() : ''; }
        resolve(String(name).split(';')[0].replace(/\s+/g, ' ').trim());
      });
    } catch { resolve(''); }
  });
}

/** Short real CPU workload. Returns rough single-thread Mops/sec. */
function cpuBench() {
  const start = Date.now();
  let x = 0, ops = 0;
  while (Date.now() - start < 350) {
    for (let i = 0; i < 100000; i++) x += Math.sqrt(i * 2.5) + (x % 7);
    ops += 100000;
  }
  const secs = (Date.now() - start) / 1000 || 1;
  return { mops: Math.round(ops / secs / 1e6), _sink: x };
}

function gpuTier(name) {
  const n = (name || '').toLowerCase();
  if (!n) return 0; // unknown
  if (/rtx\s?(50|40|30)|rtx\s?20[78]0|rx\s?(9\d{3}|8\d{3}|7[6-9]\d{2}|6[89]\d{2})|arc\s?a7|apple m[23459]/.test(n)) return 3;
  if (/gtx\s?(16|10)\d{2}|rtx\s?20[5-7]0|rtx\s?20[1-6]0|rx\s?(5[6-9]\d{2}|6[0-7]\d{2}|5[5-7]0)|arc\s?a[35]|apple m1/.test(n)) return 2;
  if (/uhd|hd graphics|iris|vega\s?\d|radeon\s?graphics|integrated|microsoft basic/.test(n)) return 1;
  return 2; // a named card we don't recognise — assume mid
}

async function analyze() {
  const cpu = cpuInfo();
  const ramMb = Math.floor(os.totalmem() / 1048576);
  const gpu = await gpuName();
  const { mops } = cpuBench();

  const cpuScore = (cpu.threads >= 12 && mops >= 110) ? 3 : (cpu.threads >= 6 && mops >= 65) ? 2 : 1;
  const ramScore = ramMb >= 15000 ? 3 : ramMb >= 7500 ? 2 : 1;
  const gScore = gpuTier(gpu); // 0 unknown, 1 low, 2 mid, 3 high
  const gEff = gScore || 2;    // treat unknown as mid for the decision

  let preset;
  if (cpuScore <= 1 || ramScore <= 1 || gEff <= 1) preset = 'potato';
  else if (cpuScore >= 3 && gEff >= 3 && ramScore >= 2) preset = 'quality';
  else preset = 'balanced';

  const names = { potato: 'Most FPS', balanced: 'Balanced', quality: 'Best looks' };
  const weakest = [['CPU', cpuScore], ['GPU', gEff], ['RAM', ramScore]].sort((a, b) => a[1] - b[1])[0][0];
  const reason = preset === 'quality'
    ? 'Your CPU, GPU and RAM all have plenty to spare, so go for looks.'
    : preset === 'potato'
      ? `Your ${weakest} is the limit here, so this keeps frames high.`
      : `Your PC will run this smoothly. The ${weakest} is what holds it back from more.`;

  return { cpu: cpu.model, threads: cpu.threads, ramMb, gpu: gpu || 'Unknown GPU', mops, preset, presetName: names[preset], reason };
}

module.exports = { analyze };

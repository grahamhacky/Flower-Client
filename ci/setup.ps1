# CI (Windows): tries Flower's installer the way people meet it. Leaves Flower freshly installed for ci/smoke.js.
param([string]$Setup)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Windows.Forms, System.Drawing
Add-Type @'
using System; using System.Runtime.InteropServices;
public static class U {
  [DllImport("user32.dll")] public static extern bool SystemParametersInfo(uint a, uint b, IntPtr v, uint c);
  [DllImport("user32.dll")] public static extern void mouse_event(uint f, int x, int y, uint d, UIntPtr e);
  [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr h, out R r); public struct R { public int L, T, Ri, B; }
}
'@
$want = (Get-Content launcher/package.json | ConvertFrom-Json).version
$home0 = "$env:LOCALAPPDATA\Programs\Flower Client"
$script:fails = 0
function Ok($what, $good) { if (-not $good) { $script:fails++ }; Write-Host "[setup] $(if ($good) {'PASS'} else {'FAIL'}) $what" }
function Shot($name) { $b = [System.Windows.Forms.Screen]::PrimaryScreen.Bounds; $p = New-Object System.Drawing.Bitmap $b.Width, $b.Height; [System.Drawing.Graphics]::FromImage($p).CopyFromScreen(0, 0, 0, 0, $p.Size); $p.Save("$pwd/smoke/setup-$name.png") }
function Entry { Get-ItemProperty 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\*' -ErrorAction SilentlyContinue | Where-Object { $_.DisplayName -like 'Flower Client*' } | Select-Object -First 1 }
function Stop-Flower { Get-Process 'Flower Client' -ErrorAction SilentlyContinue | Stop-Process -Force; Start-Sleep 1 }
function Remove-Flower { Stop-Flower; $e = Entry; if ($e) { Start-Process cmd -ArgumentList "/c `"$($e.UninstallString) /S`"" -Wait -WindowStyle Hidden; for ($i = 0; $i -lt 40 -and (Entry); $i++) { Start-Sleep 1 }; Start-Sleep 2 } }
function At($p, $x, $y) { $r = New-Object U+R; $p.Refresh(); [void][U]::GetWindowRect($p.MainWindowHandle, [ref]$r); $s = ($r.Ri - $r.L) / 900; [System.Windows.Forms.Cursor]::Position = New-Object System.Drawing.Point ([int]($r.L + $x * $s)), ([int]($r.T + $y * $s)); Start-Sleep -Milliseconds 250 }
function Click { [U]::mouse_event(2, 0, 0, 0, [UIntPtr]::Zero); [U]::mouse_event(4, 0, 0, 0, [UIntPtr]::Zero) }
function Leftovers { @(Get-ChildItem $env:TEMP -Directory -Filter 'flower-setup-*' -ErrorAction SilentlyContinue).Count }

# latest.yml is what every installed copy checks an update against
$yml = Get-Content launcher/dist/latest.yml -Raw
$sum = [Convert]::ToBase64String([System.Security.Cryptography.SHA512]::Create().ComputeHash([IO.File]::ReadAllBytes($Setup)))
Ok 'latest.yml matches the installer' ($yml.Contains($sum) -and $yml.Contains("size: $((Get-Item $Setup).Length)") -and $yml.Contains("version: $want"))

# 1: silently, into a folder of someone's choosing
$own = "$env:TEMP\my games\Flower Client"
$p = Start-Process $Setup -ArgumentList "/S --no-desktop-shortcut /D=$own" -Wait -PassThru
Ok "silent install to a chosen folder (code $($p.ExitCode))" ($p.ExitCode -eq 0 -and (Test-Path "$own\Flower Client.exe"))
Ok 'no desktop shortcut when it is off' (-not (Test-Path "$([Environment]::GetFolderPath('Desktop'))\Flower Client.lnk"))
Remove-Flower; Ok 'removed again' (-not (Entry) -and -not (Test-Path "$own\Flower Client.exe"))

# 2: an update from the last public version, started the way the launcher's updater does it
[void][U]::SystemParametersInfo(0x1043, 0, [IntPtr]1, 0) # animation effects on, like on most PCs
Invoke-WebRequest 'https://github.com/grahamhacky/Flower-Client/releases/download/v4.0.0/Flower-Client-Setup-4.0.0.exe' -OutFile "$env:TEMP\old.exe"
Start-Process "$env:TEMP\old.exe" -ArgumentList '/S' -Wait
Ok "4.0.0 is on first: $((Entry).DisplayVersion)" ((Entry).DisplayVersion -eq '4.0.0')
Start-Process "$home0\Flower Client.exe"; Start-Sleep 8
$p = Start-Process $Setup -ArgumentList '--updated --force-run' -PassThru
for ($i = 0; $i -lt 90 -and -not $p.HasExited; $i++) { Start-Sleep 1; if ($i -in 2, 14, 22) { Shot "update-$i" } }
Start-Sleep 6; Shot 'updated'
Ok "updated to $((Entry).DisplayVersion) in $i s" ($p.HasExited -and (Entry).DisplayVersion -eq $want)
Ok 'Flower opened again by itself' ([bool](Get-Process 'Flower Client' -ErrorAction SilentlyContinue))
Remove-Flower

# 3: by hand
$p = Start-Process $Setup -PassThru
foreach ($n in 1..5) { Start-Sleep -Milliseconds 900; Shot "bloom$n" }
Start-Sleep 2; At $p 100 426; Shot 'hover'; Click; Start-Sleep -Milliseconds 400; Shot 'shortcut-off'; Click; Start-Sleep -Milliseconds 300
At $p 100 456; Click; Start-Sleep 2; Shot 'folder'; [System.Windows.Forms.SendKeys]::SendWait('{ESC}'); Start-Sleep 1
At $p 200 350; $t = Get-Date; Click
for ($i = 0; $i -lt 240; $i++) { Start-Sleep -Milliseconds 500; if ($i % 5 -eq 1 -and $i -lt 90) { Shot ('work{0:d2}' -f $i) }; $e = Entry; if ($e -and (Leftovers) -eq 0) { break } }
Ok "installed by clicking, $([int]((Get-Date) - $t).TotalSeconds) s" ((Entry).DisplayVersion -eq $want -and (Test-Path "$home0\Flower Client.exe"))
Ok 'desktop shortcut made' (Test-Path "$([Environment]::GetFolderPath('Desktop'))\Flower Client.lnk")
Start-Sleep 5; Shot 'done'; Ok 'the window is still there' (-not $p.HasExited)
if (-not $p.HasExited) { [void]$p.Refresh(); [System.Windows.Forms.SendKeys]::SendWait('{ENTER}') }
Start-Sleep 7; Ok 'Enter on Open Flower opens it and closes the installer' ($p.HasExited -and [bool](Get-Process 'Flower Client' -ErrorAction SilentlyContinue))
Stop-Flower
$p = Start-Process $Setup -PassThru; Start-Sleep 6; Shot 'again'; [System.Windows.Forms.SendKeys]::SendWait('{ESC}'); Start-Sleep 2; Ok 'Esc closes it' $p.HasExited
if (-not $p.HasExited) { $p.Kill() }
Ok 'nothing left in Temp' ((Leftovers) -eq 0)
[void][U]::SystemParametersInfo(0x1043, 0, [IntPtr]::Zero, 0) # back off, for ci/smoke.js
Write-Host "[setup] DONE fails=$script:fails"
if ($script:fails) { throw "$script:fails installer checks failed" }

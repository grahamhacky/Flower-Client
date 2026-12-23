using System;
using System.Diagnostics;
using System.IO;
using System.Reflection;
using System.Threading;
using Microsoft.Win32;

/// What's already on this PC.
class Existing {
    public string Folder, Version;
    public static Existing Find() {
        try {
            using (var all = Registry.CurrentUser.OpenSubKey(@"Software\Microsoft\Windows\CurrentVersion\Uninstall"))
                foreach (string name in all.GetSubKeyNames())
                    using (var k = all.OpenSubKey(name)) {
                        string shown = k.GetValue("DisplayName") as string, un = k.GetValue("UninstallString") as string;
                        if (shown == null || un == null || !shown.StartsWith(Info.Name)) continue;
                        un = un.TrimStart('"'); int q = un.IndexOf(".exe", StringComparison.OrdinalIgnoreCase);
                        string dir = q < 0 ? null : Path.GetDirectoryName(un.Substring(0, q + 4));
                        if (dir != null && File.Exists(Path.Combine(dir, Info.Exe))) return new Existing { Folder = dir, Version = k.GetValue("DisplayVersion") as string ?? "" };
                    }
        } catch (Exception) { }
        return null;
    }
    /// Below zero when what's here is older than this installer.
    public int Compare() {
        Version a, b;
        return System.Version.TryParse(Version.Split('-')[0], out a) && System.Version.TryParse(Info.Version.Split('-')[0], out b) ? a.CompareTo(b) : -1;
    }
}

/// Puts Flower on the PC. The files and the registry are done by electron-builder's own installer, run silently: it
/// also makes the uninstaller, and updates already rely on it. This unpacks it, runs it, and measures how far it is.
class Engine {
    public volatile float Progress;
    public volatile string Step = "Getting ready";
    public volatile bool Finished;
    public volatile string Problem;
    public string Folder;

    public static string DefaultFolder() { return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Programs", Info.Name); }
    /// A picked folder always gets a Flower folder of its own: removing Flower removes everything in it.
    public static string Own(string picked) { return string.Equals(Path.GetFileName(picked.TrimEnd('\\', '/')), Info.Name, StringComparison.OrdinalIgnoreCase) ? picked : Path.Combine(picked, Info.Name); }

    public void Start(string folder, bool custom, bool shortcut, bool updated) {
        Folder = folder; Progress = 0; Finished = false; Problem = null; Step = "Getting ready";
        var t = new Thread(() => {
            try { if (updated) { Step = "Closing Flower"; WaitForFlower(8000); Step = "Getting ready"; } Run(custom, shortcut, updated); }
            catch (UnauthorizedAccessException) { Problem = "Windows wouldn't let Flower write to that folder. Pick another one, or close whatever is using it."; }
            catch (IOException e) { Problem = Full(e) ? "The drive is full. Free up about " + Mb(Info.Size * 2) + " and try again." : "A file couldn't be written. Close Flower if it's open and try again. (" + e.Message.Trim() + ")"; }
            catch (Exception e) { Problem = e.Message; }
            Finished = true;
        });
        t.IsBackground = true; t.Start();
    }
    static bool Full(IOException e) { int c = System.Runtime.InteropServices.Marshal.GetHRForException(e) & 0xFFFF; return c == 112 || c == 39; }
    public static string Mb(long b) { return Math.Max(1, (int)Math.Round(b / 1e6 / 10) * 10) + " MB"; }

    static long Free(string path) { try { return new DriveInfo(Path.GetPathRoot(Path.GetFullPath(path))).AvailableFreeSpace; } catch (Exception) { return long.MaxValue; } }
    static long Size(string dir) {
        long n = 0;
        try { foreach (var f in new DirectoryInfo(dir).EnumerateFiles("*", SearchOption.AllDirectories)) try { n += f.Length; } catch (Exception) { } } catch (Exception) { } // things come and go while we look
        return n;
    }

    /// Writes the inner installer to its own folder in Temp and gives back its path.
    public static string Unpack(string temp, Action<float> at) {
        Directory.CreateDirectory(temp);
        string file = Path.Combine(temp, "flower-engine.exe");
        using (var from = Assembly.GetExecutingAssembly().GetManifestResourceStream("engine.exe"))
        using (var to = File.Create(file)) {
            var b = new byte[1 << 20]; int n; long done = 0;
            while ((n = from.Read(b, 0, b.Length)) > 0) { to.Write(b, 0, n); done += n; at(done / (float)from.Length); }
        }
        return file;
    }
    public static string TempFolder() { return Path.Combine(Path.GetTempPath(), "flower-setup-" + Process.GetCurrentProcess().Id); }
    public static void Clean(string temp) { for (int i = 0; i < 8; i++) try { if (Directory.Exists(temp)) Directory.Delete(temp, true); return; } catch (Exception) { Thread.Sleep(250); } }

    void Run(bool custom, bool shortcut, bool updated) {
        string temp = TempFolder();
        long engine; using (var s = Assembly.GetExecutingAssembly().GetManifestResourceStream("engine.exe")) engine = s.Length;
        string root = Path.GetPathRoot(Path.GetFullPath(Folder)), tempRoot = Path.GetPathRoot(temp);
        bool same = string.Equals(root, tempRoot, StringComparison.OrdinalIgnoreCase);
        long needTemp = engine * 2 + Info.Size + (same ? Info.Size : 0);
        if (Free(temp) < needTemp) { Problem = "There isn't enough room on " + tempRoot + " Free up about " + Mb(needTemp) + " and try again. Most of it is given back afterwards."; return; }
        if (!same && Free(Folder) < Info.Size) { Problem = "There isn't enough room on " + root + " Flower needs about " + Mb(Info.Size) + "."; return; }
        try {
            string file = Unpack(temp, p => Progress = p * .12f);
            var info = new ProcessStartInfo(file) { UseShellExecute = false, WorkingDirectory = temp };
            info.EnvironmentVariables["TEMP"] = info.EnvironmentVariables["TMP"] = temp; // so its unpacking can be measured
            // the folder has to come last and without quotes
            info.Arguments = "/S" + (updated ? " --updated" : "") + (shortcut ? "" : " --no-desktop-shortcut") + (custom ? " /D=" + Folder : "");
            using (var p = Process.Start(info)) {
                bool copying = false; string exe = Path.Combine(Folder, Info.Exe);
                while (!p.WaitForExit(120)) {
                    if (!copying) {
                        float a = Math.Max(0, Size(temp) - engine) / (float)Math.Max(1, Info.Size); // the packed copy counts at first, so it's a little ahead of itself
                        if (a > .02f) Step = "Unpacking";
                        Progress = Math.Max(Progress, .12f + .5f * Math.Min(1, a));
                        if (a >= .995f && Directory.Exists(Folder)) { copying = true; Step = "Copying files"; }
                    } else {
                        float b = Size(Folder) / (float)Math.Max(1, Info.Size);
                        Progress = Math.Max(Progress, .62f + .36f * Math.Min(1, b));
                        if (b > .99f) Step = "Finishing up";
                    }
                }
                if (p.ExitCode != 0) { Problem = "The install stopped before it was done (code " + p.ExitCode + "). Close Flower if it's open and try again."; return; }
                var now = Existing.Find();
                if (now != null) { Folder = now.Folder; exe = Path.Combine(Folder, Info.Exe); }
                if (!File.Exists(exe)) { Problem = "The install finished but Flower isn't there. An antivirus may have removed it."; return; }
            }
            Progress = 1; Step = "Done";
        } finally { Clean(temp); }
    }

    public static void Open(string folder, bool updated) {
        var i = new ProcessStartInfo(Path.Combine(folder, Info.Exe)) { WorkingDirectory = folder, UseShellExecute = true };
        if (updated) i.Arguments = "--updated";
        Process.Start(i);
    }
    /// Flower asks for the update and then closes itself: give it a moment to do that.
    public static void WaitForFlower(int ms) {
        var w = Stopwatch.StartNew();
        while (w.ElapsedMilliseconds < ms && Running()) Thread.Sleep(150);
    }
    public static bool Running() { var p = Process.GetProcessesByName(Path.GetFileNameWithoutExtension(Info.Exe)); foreach (var x in p) x.Dispose(); return p.Length > 0; }
}

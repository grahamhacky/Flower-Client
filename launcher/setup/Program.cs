using System;
using System.Diagnostics;
using System.Linq;
using System.Threading;
using System.Windows.Forms;

/// Flower's installer. On its own it shows the window. The launcher's updater runs it with --updated: it shows the same
/// window, installs without asking anything and opens Flower again. With /S it shows nothing and passes everything on.
static class Program {
    [STAThread]
    static int Main(string[] args) {
        if (args.Any(a => a.Equals("/S", StringComparison.OrdinalIgnoreCase))) return Silent();
        bool first; using (new Mutex(true, "FlowerClientSetup", out first)) {
            if (!first) return 0; // one is already open
            bool updated = args.Contains("--updated");
            Application.EnableVisualStyles();
            Application.Run(new Window(updated));
        }
        return 0;
    }
    static int Silent() {
        string temp = Engine.TempFolder();
        try {
            // as typed, because /D= has to stay last and unquoted
            string line = Environment.CommandLine, rest = line.StartsWith("\"") ? line.Substring(line.IndexOf('"', 1) + 1) : line.Contains(" ") ? line.Substring(line.IndexOf(' ')) : "";
            using (var p = Process.Start(new ProcessStartInfo(Engine.Unpack(temp, x => { }), rest.Trim()) { UseShellExecute = false, WorkingDirectory = temp })) { p.WaitForExit(); return p.ExitCode; }
        } catch (Exception) { return 1; }
        finally { Engine.Clean(temp); }
    }
}

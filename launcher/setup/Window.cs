using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.Drawing.Imaging;
using System.Drawing.Text;
using System.IO;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Windows.Forms;

/// The installer's one window: the flower, one big button and a short list. While it installs, the flower closes to a
/// bud and opens again as far as the install has got. Everything is drawn here; the mouse, the keyboard and screen
/// readers all go through the same list of items.
class Window : Form {
    enum State { Ready, Working, Done, Failed }
    class Item { public string Id, Label, Value; public RectangleF At; public bool Big; public Action Run; }

    const int WideU = 900, HighU = 560, Left0 = 40;
    static readonly Color Bg = C(0x08080B), Lift = C(0x2A2028), Go = C(0xFF8FA6), Go2 = C(0xFFB0C0), On = C(0x1A0409), White = Color.White, Soft = C(0xB3A6AF);
    static Color C(int rgb) { return Color.FromArgb(255, rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255); }

    readonly float s; // pixels per unit, so it's sharp on every screen
    readonly int cw, ch, cols, rows;
    readonly byte[] glyph; readonly int[] color, pixels;
    readonly Bitmap canvas; readonly byte[][] atlas;
    readonly string[] word;
    readonly PrivateFontCollection thin = new PrivateFontCollection(), bold = new PrivateFontCollection();
    readonly Dictionary<string, Font> fonts = new Dictionary<string, Font>();
    readonly System.Windows.Forms.Timer timer = new System.Windows.Forms.Timer { Interval = 15 };
    readonly Stopwatch clock = Stopwatch.StartNew();
    readonly bool still, updating;
    readonly Existing here = Existing.Find();
    readonly Engine engine = new Engine();
    readonly StringFormat plain = (StringFormat)StringFormat.GenericTypographic.Clone();

    State state = State.Ready;
    List<Item> items = new List<Item>();
    int sel; bool keys; Item over;
    bool shortcut = true, custom; string folder;
    float open, aim = 1, wordK, mouse, mouseX = -999, mouseY = -999, shown, inK, bar;
    double last;

    public Window(bool updating) {
        this.updating = updating;
        plain.FormatFlags |= StringFormatFlags.MeasureTrailingSpaces | StringFormatFlags.NoWrap;
        still = !Native.Animations();
        using (var g = CreateGraphics()) s = Math.Max(1, g.DpiX / 96f);
        var area = Screen.FromPoint(Cursor.Position).WorkingArea;
        s = Math.Min(s, Math.Min(area.Width / (float)WideU, area.Height / (float)HighU)); // a small screen with big scaling
        folder = here != null ? here.Folder : Engine.DefaultFolder();
        Text = "Flower"; FormBorderStyle = FormBorderStyle.None; BackColor = Bg; StartPosition = FormStartPosition.Manual; KeyPreview = true; DoubleBuffered = true; AutoScaleMode = AutoScaleMode.None;
        SetStyle(ControlStyles.AllPaintingInWmPaint | ControlStyles.UserPaint | ControlStyles.Opaque, true);
        ClientSize = new Size((int)(WideU * s), (int)(HighU * s));
        Location = new Point(area.X + (area.Width - Width) / 2, area.Y + (area.Height - Height) / 2);
        try { using (var i = Resource("icon.ico")) Icon = new Icon(i); } catch (Exception) { }

        ch = Math.Max(6, (int)Math.Round(8 * s)); cw = (int)Math.Round(ch * .6f);
        cols = (int)Math.Ceiling(Width / (float)cw); rows = (int)Math.Ceiling(Height / (float)ch);
        glyph = new byte[cols * rows]; color = new int[cols * rows]; pixels = new int[Width * Height];
        canvas = new Bitmap(Width, Height, PixelFormat.Format32bppRgb);
        AddFont(thin, "ui.ttf"); AddFont(bold, "bold.ttf");
        using (var r = new StreamReader(Resource("word.txt"))) word = r.ReadToEnd().Replace("\r", "").TrimEnd('\n').Split('\n');
        atlas = Atlas();
        if (still) { open = 1; inK = 1; wordK = 1; }
        Items();
        timer.Tick += (o, e) => Frame();
        Shown += (o, e) => { Native.Square(Handle); Activate(); if (updating) Install(); timer.Start(); };
        MouseMove += Moved; MouseLeave += (o, e) => { over = null; Cursor = Cursors.Default; };
        MouseDown += Pressed; KeyDown += Key;
        FormClosing += (o, e) => { if (state == State.Working && e.CloseReason == CloseReason.UserClosing) e.Cancel = true; }; // half an install is worse than waiting
    }
    protected override CreateParams CreateParams { get { var p = base.CreateParams; p.ClassStyle |= 0x20000; p.Style |= 0x20000; return p; } } // a shadow, and minimizing from the taskbar

    static Stream Resource(string n) { return Assembly.GetExecutingAssembly().GetManifestResourceStream(n); }
    static void AddFont(PrivateFontCollection to, string n) {
        using (var r = Resource(n)) {
            var b = new byte[r.Length]; int at = 0, k; while ((k = r.Read(b, at, b.Length - at)) > 0) at += k;
            IntPtr p = Marshal.AllocCoTaskMem(b.Length); Marshal.Copy(b, 0, p, b.Length); to.AddMemoryFont(p, b.Length); // has to stay in memory as long as the font is used
        }
    }
    Font F(bool heavy, float size) {
        string k = heavy + "/" + size; Font f;
        if (fonts.TryGetValue(k, out f)) return f;
        var family = Environment.OSVersion.Platform == PlatformID.Unix ? new FontFamily(heavy ? "JetBrains Mono ExtraBold" : "JetBrains Mono") : (heavy ? bold : thin).Families[0]; // Mono, only for looking at it, can't load fonts from memory
        var style = family.IsStyleAvailable(FontStyle.Regular) ? FontStyle.Regular : FontStyle.Bold;
        return fonts[k] = new Font(family, size * s, style, GraphicsUnit.Pixel);
    }
    /// How solid each pixel of each character is.
    byte[][] Atlas() {
        var a = new byte[Bloom.Glyphs.Length][];
        const int K = 4;
        using (var b = new Bitmap(cw * K, ch * K, PixelFormat.Format32bppRgb)) using (var g = Graphics.FromImage(b)) using (var f = new Font(F(true, 10).FontFamily, ch * K, F(true, 10).Style, GraphicsUnit.Pixel)) {
            g.TextRenderingHint = TextRenderingHint.AntiAlias;
            for (int q = 0; q < a.Length; q++) {
                g.Clear(Color.Black); string c = Bloom.Glyphs[q].ToString(); var m = g.MeasureString(c, f, 9999, plain);
                g.DrawString(c, f, Brushes.White, (cw * K - m.Width) / 2, (ch * K - m.Height) / 2, plain);
                a[q] = new byte[cw * ch];
                for (int y = 0; y < ch; y++) for (int x = 0; x < cw; x++) { int n = 0; for (int v = 0; v < K; v++) for (int u = 0; u < K; u++) n += b.GetPixel(x * K + u, y * K + v).R; a[q][y * cw + x] = (byte)(n / (K * K)); }
            }
        }
        return a;
    }

    // ================================================================ what's on it

    void Items() {
        items = new List<Item>(); over = null;
        string now = here == null ? null : here.Version;
        if (state == State.Ready) {
            int c = here == null ? 1 : here.Compare();
            Add("go", here == null ? "Install" : c < 0 ? "Update" : "Reinstall", here == null ? "No admin password needed" : c < 0 ? now + " to " + Info.Version : c == 0 ? Info.Version + " is already on this PC" : "Goes back from " + now + " to " + Info.Version, true, Install);
            if (here == null) {
                Add("shortcut", "Desktop shortcut", shortcut ? "[on]" : "[off]", false, () => { shortcut = !shortcut; Items(); });
                Add("folder", "Folder", folder, false, Pick);
            }
        } else if (state == State.Done) {
            Add("open", "Open Flower", "Sign in and press Play", true, () => { try { Engine.Open(engine.Folder, updating); } catch (Exception) { } Close(); });
            Add("close", "Close", "It's in your Start menu", false, Close);
        } else if (state == State.Failed) {
            Add("go", "Try again", "Nothing you made was touched", true, Install);
            if (here == null) Add("folder", "Folder", folder, false, Pick);
            Add("close", "Close", "", false, Close);
        }
        float y = state == State.Working ? 0 : items[0].Big ? 300 : 0;
        foreach (var i in items) { i.At = i.Big ? new RectangleF(Left0, y, 320, 96) : new RectangleF(Left0 - 10, y, 384, 28); y += i.Big ? 112 : 30; }
        if (sel >= items.Count) sel = 0;
        AccessibleName = state == State.Working ? "Installing Flower" : state == State.Failed ? "Flower couldn't be installed. " + engine.Problem : state == State.Done ? "Flower is installed" : "Install Flower";
    }
    void Add(string id, string label, string value, bool big, Action run) { items.Add(new Item { Id = id, Label = label, Value = value, Big = big, Run = run }); }

    void Pick() {
        using (var d = new FolderBrowserDialog { Description = "Where should Flower go? It gets a folder of its own inside the one you pick." }) {
            d.SelectedPath = custom ? Path.GetDirectoryName(folder) : Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData);
            if (d.ShowDialog(this) != DialogResult.OK || string.IsNullOrEmpty(d.SelectedPath)) return;
            folder = Engine.Own(d.SelectedPath); custom = true; Items();
        }
    }
    void Install() {
        state = State.Working; aim = still ? 1 : 0; shown = bar = 0; Items();
        engine.Start(folder, custom, shortcut, updating);
    }
    void Over() {
        bool ok = engine.Problem == null;
        state = ok ? State.Done : State.Failed; aim = 1; sel = 0; Items();
        if (ok && updating) { try { Engine.Open(engine.Folder, true); } catch (Exception) { return; } Close(); } // back to where they were
    }

    // ================================================================ input

    static readonly RectangleF CloseAt = new RectangleF(WideU - 48, 12, 36, 36), MinAt = new RectangleF(WideU - 86, 12, 36, 36);
    PointF U(Point p) { return new PointF(p.X / s, p.Y / s); }
    void Moved(object o, MouseEventArgs e) {
        var u = U(e.Location); over = null;
        for (int i = 0; i < items.Count; i++) if (items[i].At.Contains(u)) { over = items[i]; sel = i; keys = false; }
        if (mouseX > -900) mouse = Math.Min(1, mouse + (float)Math.Sqrt((e.X - mouseX) * (e.X - mouseX) + (e.Y - mouseY) * (e.Y - mouseY)) / (260 * s));
        mouseX = e.X; mouseY = e.Y;
        Cursor = over != null || MinAt.Contains(u) || CloseAt.Contains(u) && state != State.Working ? Cursors.Hand : Cursors.Default;
    }
    void Pressed(object o, MouseEventArgs e) {
        if (e.Button != MouseButtons.Left) return;
        var u = U(e.Location);
        if (CloseAt.Contains(u)) { if (state != State.Working) Close(); return; }
        if (MinAt.Contains(u)) { WindowState = FormWindowState.Minimized; return; }
        foreach (var i in items) if (i.At.Contains(u)) { i.Run(); return; }
        Native.Drag(Handle); // anywhere else moves the window
    }
    protected override bool ProcessDialogKey(Keys k) { return false; }
    void Key(object o, KeyEventArgs e) {
        if (e.KeyCode == Keys.Escape) { Close(); return; }
        if (items.Count == 0) return;
        if (e.KeyCode == Keys.Down || e.KeyCode == Keys.Tab && !e.Shift) { sel = keys ? (sel + 1) % items.Count : sel; if (!keys && e.KeyCode == Keys.Down) sel = (sel + 1) % items.Count; else if (!keys) sel = items.Count > 1 ? 1 : 0; keys = true; }
        else if (e.KeyCode == Keys.Up || e.KeyCode == Keys.Tab) { sel = (sel + items.Count - 1) % items.Count; keys = true; }
        else if (e.KeyCode == Keys.Enter || e.KeyCode == Keys.Space) { e.SuppressKeyPress = true; items[sel].Run(); return; }
        else return;
        e.Handled = true;
        AccessibleDescription = items[sel].Label + " " + items[sel].Value;
    }

    // ================================================================ drawing

    void Frame() {
        double now = clock.Elapsed.TotalSeconds; float dt = (float)Math.Min(.05, now - last); last = now;
        if (WindowState == FormWindowState.Minimized && state != State.Working) return;
        if (state == State.Working) {
            float p = engine.Progress;
            shown += (p - shown) * (1 - (float)Math.Exp(-dt * 5)); if (p >= 1 && shown > .985f) shown = 1;
            // it closes first, then opens as far as the install has got
            if (!still) { if (open < .06f || aim > .05f) aim = Math.Max(.04f, .04f + .96f * (float)Math.Pow(shown, 1.4)); }
            if (engine.Finished && (engine.Problem != null || shown >= 1)) Over();
        }
        open += Math.Max(-1.1f * dt, Math.Min(.46f * dt, aim - open));
        inK += ((open > .4f || state == State.Working || inK > .5f ? 1 : 0) - inK) * (1 - (float)Math.Exp(-dt * 7));
        wordK += ((open > .3f || wordK > .5f ? 1 : 0) - wordK) * (1 - (float)Math.Exp(-dt * 2.6f));
        mouse *= (float)Math.Exp(-dt * 1.7f);
        if (still && shown == bar && canvasDrawn == Look()) return; // nothing moves, so nothing to draw
        canvasDrawn = Look(); bar = shown;
        Draw(still ? 3 : (float)(now % 100000));
        Invalidate();
    }
    string canvasDrawn = "";
    string Look() { return state + "/" + sel + "/" + keys + "/" + (over == null ? "" : over.Id) + "/" + shortcut + "/" + folder + "/" + engine.Step; }

    void Draw(float t) {
        int W = canvas.Width, H = canvas.Height;
        float mx = still || mouseX < 0 ? W / 2f : mouseX, my = still || mouseY < 0 ? H / 2f : mouseY;
        Bloom.Shade(glyph, color, cols, rows, cw, ch, W * .8f - (mx / W - .5f) * 14 * s, H * .52f - (my / H - .5f) * 10 * s, H * .565f, t, open, 1, mouseX, mouseY, still ? 0 : mouse);
        // the word, typed in from the left, its letters always shuffling a little
        int X = (int)Math.Round(Left0 * s / cw), Y = (int)Math.Round(52 * s / ch); float edge = 85 * wordK * 1.06f;
        for (int j = 0; j < word.Length; j++) for (int i = 0; i < word[j].Length; i++) {
            if (word[j][i] != '#' || i > edge || X + i >= cols) continue;
            float dx = (X + i) * cw - mouseX, dy = (Y + j) * ch - mouseY, h = Math.Max(still ? 0 : (float)Math.Exp(-(dx * dx + dy * dy) / (4200 * s * s)), wordK < .97f ? Math.Max(0, 1 - (edge - i) / 5) : 0);
            int at = (Y + j) * cols + X + i;
            glyph[at] = (byte)Bloom.Glyphs.IndexOf("#%@&8#@%"[(int)((i * 7 + j * 13 + (long)Math.Floor(t * 1.6 + (i * 31 + j * 17) % 11 / 11f)) % 8)]);
            color[at] = 0xFF0000 | (int)(255 - 112 * h) << 8 | (int)(255 - 89 * h);
        }
        for (int i = 0; i < pixels.Length; i++) pixels[i] = 0x08080B;
        for (int j = 0, i = 0; j < rows; j++) for (int c = 0; c < cols; c++, i++) {
            int q = glyph[i]; if (q == 0) continue;
            var a = atlas[q]; int r = color[i] >> 16 & 255, g = color[i] >> 8 & 255, b = color[i] & 255, x0 = c * cw, y0 = j * ch, nx = Math.Min(cw, W - x0), ny = Math.Min(ch, H - y0);
            for (int y = 0; y < ny; y++) for (int x = 0, p = (y0 + y) * W + x0, m = y * cw; x < nx; x++, p++, m++) { int k = a[m]; if (k > 0) pixels[p] = (8 + ((r - 8) * k >> 8)) << 16 | (8 + ((g - 8) * k >> 8)) << 8 | 11 + ((b - 11) * k >> 8); }
        }
        var d = canvas.LockBits(new Rectangle(0, 0, W, H), ImageLockMode.WriteOnly, PixelFormat.Format32bppRgb);
        Marshal.Copy(pixels, 0, d.Scan0, pixels.Length); canvas.UnlockBits(d);
        using (var g = Graphics.FromImage(canvas)) { g.TextRenderingHint = TextRenderingHint.AntiAlias; Words(g); }
    }

    Color Fade(Color c) { return inK > .99f ? c : Color.FromArgb((int)(255 * inK), c); }
    void Box(Graphics g, Color c, float x, float y, float w, float h) { int x0 = (int)Math.Round(x * s), y0 = (int)Math.Round(y * s); using (var b = new SolidBrush(Fade(c))) g.FillRectangle(b, x0, y0, (int)Math.Round((x + w) * s) - x0, (int)Math.Round((y + h) * s) - y0); }
    void Say(Graphics g, string t, bool heavy, float size, Color c, float x, float y) { using (var b = new SolidBrush(Fade(c))) g.DrawString(t, F(heavy, size), b, (int)Math.Round(x * s), (int)Math.Round(y * s), plain); }
    float Wide(Graphics g, string t, bool heavy, float size) { return g.MeasureString(t, F(heavy, size), 99999, plain).Width / s; }
    /// A long path keeps its drive and as much of its end as fits.
    string Fit(Graphics g, string t, float w) {
        if (Wide(g, t, false, 13) <= w) return t;
        char bar = Path.DirectorySeparatorChar; var parts = t.Split(bar);
        for (int i = 2; i < parts.Length; i++) { string c = parts[0] + bar + "..." + bar + string.Join(bar.ToString(), parts, i, parts.Length - i); if (Wide(g, c, false, 13) <= w) return c; }
        return "..." + t.Substring(Math.Max(0, t.Length - (int)(w / Wide(g, "0", false, 13)) + 3));
    }
    IEnumerable<string> Lines(Graphics g, string t, float w) {
        string line = "";
        foreach (string part in t.Split(' ')) { string n = line == "" ? part : line + " " + part; if (line != "" && Wide(g, n, false, 13) > w) { yield return line; line = part; } else line = n; }
        yield return line;
    }

    void Words(Graphics g) {
        // window buttons, on black so petals never run through them
        var at = keys ? new PointF(-1, -1) : new PointF(mouseX / s, mouseY / s);
        Box(g, MinAt.Contains(at) ? Lift : Bg, MinAt.X, MinAt.Y, 36, 36); Box(g, White, MinAt.X + 13, MinAt.Y + 17, 10, 2);
        if (state != State.Working) {
            Box(g, CloseAt.Contains(at) ? Lift : Bg, CloseAt.X, CloseAt.Y, 36, 36);
            using (var p = new Pen(Fade(White), 2 * s)) { g.SmoothingMode = System.Drawing.Drawing2D.SmoothingMode.AntiAlias; float x = CloseAt.X + 13, y = CloseAt.Y + 13; g.DrawLine(p, x * s, y * s, (x + 10) * s, (y + 10) * s); g.DrawLine(p, (x + 10) * s, y * s, x * s, (y + 10) * s); g.SmoothingMode = System.Drawing.Drawing2D.SmoothingMode.None; }
        }

        if (state == State.Working) {
            Say(g, (int)Math.Round(shown * 100) + "%", true, 76, White, Left0 - 3, 288);
            Say(g, engine.Step, true, 16, Go, Left0, 392);
            // the bar, in characters like everything else
            float one = Wide(g, "#", true, 14); int n = (int)(320 / one), done = (int)Math.Round(n * shown);
            Say(g, new string('#', done), true, 14, Go, Left0, 422); Say(g, new string('.', n - done), true, 14, C(0x6B5B66), Left0 + done * one, 422);
            Say(g, here != null ? "Your worlds, mods and settings stay as they are." : "Usually takes under a minute.", false, 13, Soft, Left0, 452);
        } else {
            float y = 192;
            if (state == State.Failed) { Say(g, "Flower couldn't be installed", true, 16, Go, Left0, y); y += 26; foreach (string l in Lines(g, engine.Problem ?? "", 350)) { Say(g, l, false, 13, White, Left0, y); y += 19; } }
            else Say(g, state == State.Done ? "Flower is installed." : "The Minecraft client that blooms.", false, 15, state == State.Done ? White : Soft, Left0, y);
            for (int i = 0; i < items.Count; i++) {
                var it = items[i]; bool hot = keys ? i == sel : it == over; var r = it.At;
                if (it.Big) {
                    if (keys && i == sel) { Box(g, White, r.X - 5, r.Y - 5, r.Width + 10, r.Height + 10); Box(g, Bg, r.X - 3, r.Y - 3, r.Width + 6, r.Height + 6); }
                    Box(g, hot ? Go2 : Go, r.X, r.Y, r.Width, r.Height);
                    Say(g, it.Label, true, it.Label.Length > 9 ? 36 : 44, On, r.X + 20, r.Y + (it.Label.Length > 9 ? 13 : 8)); Say(g, it.Value, true, 13, On, r.X + 22, r.Y + 65);
                } else {
                    if (hot) Box(g, Go, r.X, r.Y, r.Width, r.Height); else Box(g, Bg, r.X, r.Y, r.Width, r.Height);
                    Say(g, it.Label, true, 13, hot ? On : White, r.X + 10, r.Y + 5);
                    float x = it.Id == "close" && it.Value == "" ? 0 : it.Id == "close" ? 90 : it.Id == "folder" ? 90 : 160;
                    bool lit = it.Id == "shortcut" && shortcut;
                    string v = it.Id == "folder" ? Fit(g, it.Value, 204) : it.Value;
                    Say(g, v, it.Id == "shortcut", 13, hot ? On : lit ? Go : Soft, r.X + x, r.Y + 5);
                    if (it.Id == "folder") Say(g, "Change", true, 13, hot ? On : Go, r.X + r.Width - 10 - Wide(g, "Change", true, 13), r.Y + 5);
                }
            }
        }
        Say(g, "Flower " + Info.Version + " for Minecraft 1.21.11", false, 12, Soft, Left0, HighU - 34);
        using (var p = new Pen(Lift)) g.DrawRectangle(p, 0, 0, canvas.Width - 1, canvas.Height - 1);
    }
    protected override void OnPaint(PaintEventArgs e) { e.Graphics.CompositingMode = System.Drawing.Drawing2D.CompositingMode.SourceCopy; e.Graphics.DrawImageUnscaled(canvas, 0, 0); }
}

static class Native {
    [DllImport("user32.dll")] static extern bool SystemParametersInfo(uint a, uint b, ref int v, uint c);
    [DllImport("user32.dll")] static extern bool ReleaseCapture();
    [DllImport("user32.dll")] static extern IntPtr SendMessage(IntPtr h, int m, IntPtr w, IntPtr l);
    [DllImport("dwmapi.dll")] static extern int DwmSetWindowAttribute(IntPtr h, int a, ref int v, int n);
    /// Off when someone turned "Animation effects" off in Windows.
    public static bool Animations() { try { int v = 1; return !SystemParametersInfo(0x1042, 0, ref v, 0) || v != 0; } catch (Exception) { return true; } }
    public static void Drag(IntPtr h) { try { ReleaseCapture(); SendMessage(h, 0xA1, (IntPtr)2, IntPtr.Zero); } catch (Exception) { } }
    public static void Square(IntPtr h) { try { int v = 1; DwmSetWindowAttribute(h, 33, ref v, 4); } catch (Exception) { } }
}

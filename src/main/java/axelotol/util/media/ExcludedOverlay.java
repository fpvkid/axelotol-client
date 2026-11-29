package axelotol.util.media;

import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Platform;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.GDI32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.*;
import com.sun.jna.platform.win32.WinGDI;
import com.sun.jna.platform.win32.WinNT.HANDLE;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;
import java.nio.ByteBuffer;
import org.lwjgl.system.MemoryUtil;

public final class ExcludedOverlay implements AutoCloseable {
    public static final int EXCLUDE_FROM_CAPTURE = 0x11;
    private static final int WS_EX_NOACTIVATE = 0x08000000;
    private static final int WS_EX_TOOLWINDOW = 0x00000080;
    private static final int WS_EX_LAYERED = 0x00080000;
    private static final int WS_EX_TRANSPARENT = 0x00000020;
    private static final int WS_POPUP = 0x80000000;
    private static final int SW_HIDE = 0, SW_SHOWNOACTIVATE = 4;
    private static final int WM_NCHITTEST = 0x0084, WM_MOUSEACTIVATE = 0x0021;

    public interface AffinityApi extends StdCallLibrary {
        boolean SetWindowDisplayAffinity(HWND window, int affinity);
        boolean GetWindowDisplayAffinity(HWND window, IntByReference affinity);
        boolean IsIconic(HWND window);
        boolean ClientToScreen(HWND window, POINT point);
        Pointer LoadCursorW(Pointer instance, Pointer resource);
        boolean DrawIconEx(HDC dc, int x, int y, Pointer icon, int width, int height,
                           int animationStep, HBRUSH brush, int flags);
        int GetDpiForWindow(HWND window);
        int GetSystemMetricsForDpi(int index, int dpi);
    }

    public interface NtApi extends StdCallLibrary {
        int RtlGetVersion(Pointer version);
    }

    private final User32 user = User32.INSTANCE;
    private final GDI32 gdi = GDI32.INSTANCE;
    private final AffinityApi affinity = Native.load("user32", AffinityApi.class, W32APIOptions.DEFAULT_OPTIONS);
    private final String className = "AxelotolPrivateFrame_" + Long.toUnsignedString(System.nanoTime());
    private final WinUser.WindowProc procedure = (window, message, wParam, lParam) -> {
        if (message == WM_NCHITTEST) return new LRESULT(-1);
        if (message == WM_MOUSEACTIVATE) return new LRESULT(3);
        return user.DefWindowProc(window, message, wParam, lParam);
    };
    private final HWND owner;
    private HWND window;
    private HDC dc;
    private HBITMAP bitmap;
    private HANDLE oldBitmap;
    private Pointer pixels;
    private Pointer arrowCursor;
    private int width, height;
    private boolean registered, visible;

    public static boolean supported() {
        if (!Platform.isWindows()) return false;
        try (Memory version = new Memory(284)) {
            version.clear();
            version.setInt(0, 284);
            NtApi nt = Native.load("ntdll", NtApi.class);
            return nt.RtlGetVersion(version) == 0 && version.getInt(12) >= 19041;
        } catch (LinkageError | RuntimeException unavailable) {
            return false;
        }
    }

    public ExcludedOverlay(long nativeOwner) {
        if (!supported()) throw new IllegalStateException("Selfmedia requires Windows 10 2004 or later");
        owner = new HWND(new Pointer(nativeOwner));
        try {
            WinUser.WNDCLASSEX wc = new WinUser.WNDCLASSEX();
            wc.cbSize = wc.size();
            wc.lpfnWndProc = procedure;
            wc.lpszClassName = className;
            if (user.RegisterClassEx(wc).intValue() == 0) throw failure("RegisterClassEx");
            registered = true;
            window = user.CreateWindowEx(WS_EX_NOACTIVATE | WS_EX_TOOLWINDOW | WS_EX_LAYERED | WS_EX_TRANSPARENT,
                    className, "", WS_POPUP, 0, 0, 1, 1, owner, null, null, null);
            if (window == null) throw failure("CreateWindowEx");

            if (!affinity.SetWindowDisplayAffinity(window, EXCLUDE_FROM_CAPTURE)
                    || displayAffinity() != EXCLUDE_FROM_CAPTURE) throw failure("SetWindowDisplayAffinity");
        } catch (RuntimeException | LinkageError error) {
            close();
            throw error;
        }
    }

    private static IllegalStateException failure(String operation) {
        return new IllegalStateException(operation + " failed (Windows error " + Native.getLastError() + ")");
    }

    public int displayAffinity() {
        IntByReference value = new IntByReference();
        if (window == null || !affinity.GetWindowDisplayAffinity(window, value)) throw failure("GetWindowDisplayAffinity");
        return value.getValue();
    }

    public void hide() {
        if (window != null && visible) user.ShowWindow(window, SW_HIDE);
        visible = false;
    }

    public boolean ownerVisible() {
        HWND foreground = user.GetForegroundWindow();
        return user.IsWindowVisible(owner) && !affinity.IsIconic(owner)
                && (owner.equals(foreground) || (window != null && window.equals(foreground)));
    }

    public void present(ByteBuffer rgba, int frameWidth, int frameHeight) {
        present(rgba, frameWidth, frameHeight, false);
    }

    public void present(ByteBuffer rgba, int frameWidth, int frameHeight, boolean privateCursor) {
        present(rgba, frameWidth, frameHeight, privateCursor, false);
    }

    public void presentBgra(ByteBuffer bgra, int frameWidth, int frameHeight, boolean privateCursor) {
        present(bgra, frameWidth, frameHeight, privateCursor, true);
    }

    private void present(ByteBuffer source, int frameWidth, int frameHeight, boolean privateCursor, boolean bgra) {
        if (window == null) return;
        if (!ownerVisible()) { hide(); return; }
        RECT bounds = new RECT();
        POINT origin = new POINT();
        if (!user.GetClientRect(owner, bounds) || !affinity.ClientToScreen(owner, origin)) { hide(); return; }
        int w = bounds.right - bounds.left, h = bounds.bottom - bounds.top;
        if (w != frameWidth || h != frameHeight || w <= 0 || h <= 0) { hide(); return; }
        int bytes = Math.multiplyExact(Math.multiplyExact(w, h), 4);
        if (source.remaining() != bytes) throw new IllegalArgumentException("Invalid private frame dimensions");
        ensureBitmap(w, h);
        FramePixels.toBgra(source, Pointer.nativeValue(pixels), w, h, bgra, false);
        if (privateCursor) drawCursor(origin);
        WinUser.SIZE size = new WinUser.SIZE(w, h);
        WinUser.BLENDFUNCTION blend = new WinUser.BLENDFUNCTION();
        blend.BlendOp = 0;

        blend.SourceConstantAlpha = (byte) 254;

        blend.AlphaFormat = 0;
        if (!user.UpdateLayeredWindow(window, null, origin, size, dc, new POINT(), 0, blend, 2)) {
            hide();
            throw failure("UpdateLayeredWindow");
        }

        if (!visible) user.ShowWindow(window, SW_SHOWNOACTIVATE);
        visible = true;
    }

    private void drawCursor(POINT origin) {
        POINT cursor = new POINT();
        if (!user.GetCursorPos(cursor)) return;
        int x = cursor.x - origin.x, y = cursor.y - origin.y;
        if (x < 0 || y < 0 || x >= width || y >= height) return;
        drawCursorAt(x, y);
    }

    private void drawCursorAt(int x, int y) {
        if (arrowCursor == null) arrowCursor = affinity.LoadCursorW(null, Pointer.createConstant(32512));
        if (arrowCursor == null) throw failure("LoadCursorW");
        int dpi = affinity.GetDpiForWindow(owner);
        int cw = Math.max(1, affinity.GetSystemMetricsForDpi(13, dpi));
        int ch = Math.max(1, affinity.GetSystemMetricsForDpi(14, dpi));
        if (!affinity.DrawIconEx(dc, x, y, arrowCursor, cw, ch, 0, null, 3)) throw failure("DrawIconEx");

        long data = Pointer.nativeValue(pixels);
        for (int py = Math.max(0, y); py < Math.min(height, y + ch); py++) {
            for (int px = Math.max(0, x); px < Math.min(width, x + cw); px++) {
                long address = data + ((long) py * width + px) * 4;
                MemoryUtil.memPutInt(address, MemoryUtil.memGetInt(address) | 0xFF000000);
            }
        }
    }

    private void ensureBitmap(int w, int h) {
        if (bitmap != null && width == w && height == h) return;
        releaseBitmap();
        dc = gdi.CreateCompatibleDC(null);
        if (dc == null) throw failure("CreateCompatibleDC");
        WinGDI.BITMAPINFO info = new WinGDI.BITMAPINFO();
        info.bmiHeader.biSize = info.bmiHeader.size();
        info.bmiHeader.biWidth = w;
        info.bmiHeader.biHeight = -h;
        info.bmiHeader.biPlanes = 1;
        info.bmiHeader.biBitCount = 32;
        info.bmiHeader.biCompression = WinGDI.BI_RGB;
        PointerByReference output = new PointerByReference();
        bitmap = gdi.CreateDIBSection(dc, info, WinGDI.DIB_RGB_COLORS, output, null, 0);
        if (bitmap == null) throw failure("CreateDIBSection");
        oldBitmap = gdi.SelectObject(dc, bitmap);
        pixels = output.getValue();
        width = w;
        height = h;
    }

    private void releaseBitmap() {
        if (dc != null && oldBitmap != null) gdi.SelectObject(dc, oldBitmap);
        if (bitmap != null) gdi.DeleteObject(bitmap);
        if (dc != null) gdi.DeleteDC(dc);
        dc = null;
        bitmap = null;
        oldBitmap = null;
        pixels = null;
        width = height = 0;
    }

    @Override
    public void close() {
        hide();
        releaseBitmap();
        if (window != null) user.DestroyWindow(window);
        window = null;
        if (registered) user.UnregisterClass(className, null);
        registered = false;
    }
}

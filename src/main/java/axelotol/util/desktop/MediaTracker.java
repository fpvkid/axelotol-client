package axelotol.util.desktop;

import com.sun.jna.Native;
import com.sun.jna.Platform;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.platform.win32.COM.COMInvoker;
import com.sun.jna.platform.win32.Guid;
import com.sun.jna.platform.win32.WinNT;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.StdCallLibrary;

import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public final class MediaTracker {
    public interface ComBase extends StdCallLibrary {
        ComBase INSTANCE = Native.load("combase", ComBase.class);
        WinNT.HRESULT RoInitialize(int initType);
        void RoUninitialize();
        WinNT.HRESULT WindowsCreateString(WString sourceString, int length, PointerByReference string);
        WinNT.HRESULT WindowsDeleteString(Pointer string);
        WinNT.HRESULT RoGetActivationFactory(Pointer activatableClassId, Guid.REFIID iid, PointerByReference factory);
    }

    private static final class ComRef extends COMInvoker {
        ComRef(Pointer p) {
            setPointer(p);
        }
        int call(int index, Object... args) {
            Object[] full = new Object[args.length + 1];
            full[0] = getPointer();
            System.arraycopy(args, 0, full, 1, args.length);
            return _invokeNativeInt(index, full);
        }
        void free() {
            if (getPointer() != null) call(2);
        }
    }

    private static final String CLASS_NAME = "Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager";
    private static final Guid.REFIID STATICS_IID = new Guid.REFIID(new Guid.IID("{2050c4ee-11a0-57de-aed7-c97c70338245}"));
    private static final Guid.REFIID ASYNC_INFO_IID = new Guid.REFIID(new Guid.IID("{00000036-0000-0000-C000-000000000046}"));
    private static volatile boolean active;
    private static volatile boolean started;

    private MediaTracker() {}

    public static boolean isPlaying() {
        if (!Platform.isWindows()) return false;
        ensureWorker();
        return active;
    }

    private static synchronized void ensureWorker() {
        if (started) return;
        started = true;
        var worker = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "axelotol-media-tracker");
            t.setDaemon(true);
            return t;
        });
        worker.scheduleWithFixedDelay(MediaTracker::poll, 0L, 500L, TimeUnit.MILLISECONDS);
    }

    private static void poll() {
        active = query();
    }

    private static boolean query() {
        try {
            ComBase.INSTANCE.RoInitialize(1);
            PointerByReference hstr = new PointerByReference();
            if (ComBase.INSTANCE.WindowsCreateString(new WString(CLASS_NAME), CLASS_NAME.length(), hstr).intValue() != 0) return false;

            PointerByReference factoryRef = new PointerByReference();
            WinNT.HRESULT hr = ComBase.INSTANCE.RoGetActivationFactory(hstr.getValue(), STATICS_IID, factoryRef);
            ComBase.INSTANCE.WindowsDeleteString(hstr.getValue());
            if (hr.intValue() != 0 || factoryRef.getValue() == null) return false;

            ComRef factory = new ComRef(factoryRef.getValue());
            PointerByReference opRef = new PointerByReference();
            int hrOp = factory.call(6, opRef);
            factory.free();
            if (hrOp != 0 || opRef.getValue() == null) return false;

            ComRef asyncOp = new ComRef(opRef.getValue());
            PointerByReference infoRef = new PointerByReference();
            asyncOp.call(0, ASYNC_INFO_IID.getPointer(), infoRef);
            if (infoRef.getValue() != null) {
                ComRef asyncInfo = new ComRef(infoRef.getValue());
                IntByReference status = new IntByReference();
                for (int i = 0; i < 20; i++) {
                    asyncInfo.call(7, status);
                    if (status.getValue() != 0) break;
                    Thread.sleep(10);
                }
                asyncInfo.free();
            }

            PointerByReference mgrRef = new PointerByReference();
            int hrRes = asyncOp.call(8, mgrRef);
            asyncOp.free();
            if (hrRes != 0 || mgrRef.getValue() == null) return false;

            ComRef manager = new ComRef(mgrRef.getValue());
            PointerByReference sessionRef = new PointerByReference();
            int hrSession = manager.call(6, sessionRef);
            boolean playing = false;
            if (hrSession == 0 && sessionRef.getValue() != null) {
                ComRef session = new ComRef(sessionRef.getValue());
                PointerByReference infoObjRef = new PointerByReference();
                if (session.call(9, infoObjRef) == 0 && infoObjRef.getValue() != null) {
                    ComRef pbInfo = new ComRef(infoObjRef.getValue());
                    IntByReference pbStatus = new IntByReference();
                    if (pbInfo.call(7, pbStatus) == 0 && pbStatus.getValue() == 4) {
                        playing = true;
                    }
                    pbInfo.free();
                }
                session.free();
            }

            if (!playing) {
                PointerByReference sessionsRef = new PointerByReference();
                if (manager.call(7, sessionsRef) == 0 && sessionsRef.getValue() != null) {
                    ComRef vector = new ComRef(sessionsRef.getValue());
                    IntByReference size = new IntByReference();
                    if (vector.call(7, size) == 0 && size.getValue() > 0) {
                        for (int i = 0; i < size.getValue() && !playing; i++) {
                            PointerByReference itemRef = new PointerByReference();
                            if (vector.call(6, i, itemRef) == 0 && itemRef.getValue() != null) {
                                ComRef s = new ComRef(itemRef.getValue());
                                PointerByReference itemInfoRef = new PointerByReference();
                                if (s.call(9, itemInfoRef) == 0 && itemInfoRef.getValue() != null) {
                                    ComRef pbInfo = new ComRef(itemInfoRef.getValue());
                                    IntByReference itemStatus = new IntByReference();
                                    if (pbInfo.call(7, itemStatus) == 0 && itemStatus.getValue() == 4) {
                                        playing = true;
                                    }
                                    pbInfo.free();
                                }
                                s.free();
                            }
                        }
                    }
                    vector.free();
                }
            }

            manager.free();
            return playing;
        } catch (Throwable t) {
            return false;
        } finally {
            try { ComBase.INSTANCE.RoUninitialize(); } catch (Throwable ignored) {}
        }
    }
}

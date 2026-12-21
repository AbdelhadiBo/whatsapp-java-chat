package com.whatsapp.call;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketTimeoutException;
import java.util.Enumeration;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Microphone capture, speaker playback and UDP transport for one audio call.
 *
 * <p>Audio is 16 kHz, 16-bit, mono PCM, 20 ms per packet (640 bytes). The
 * signaling server is not involved in the media path: packets go directly
 * from one client to the other.</p>
 */
public final class AudioCallManager {

    private static final float SAMPLE_RATE = 16_000f;
    private static final int SAMPLE_SIZE_BITS = 16;
    private static final int CHANNELS = 1;
    private static final int FRAME_BYTES = 640; // 20 ms of 16-bit mono audio
    private static final AudioFormat FORMAT =
            new AudioFormat(SAMPLE_RATE, SAMPLE_SIZE_BITS, CHANNELS, true, false);

    private final Consumer<String> errorHandler;
    private final AtomicBoolean errorReported = new AtomicBoolean(false);

    private DatagramSocket socket;
    private InetAddress remoteAddress;
    private int remotePort = -1;

    private TargetDataLine microphone;
    private SourceDataLine speaker;
    private Thread captureThread;
    private Thread playbackThread;
    private volatile boolean running;
    private volatile boolean muted;
    private final Object micLock = new Object();

    public AudioCallManager(Consumer<String> errorHandler) {
        this.errorHandler = errorHandler;
    }

    /** Binds the local UDP socket early so the port can be signaled to the peer. */
    public synchronized void prepare() throws IOException {
        if (socket != null && !socket.isClosed()) return;
        socket = new DatagramSocket(0);
        socket.setSoTimeout(250);
    }

    /**
     * Host advertised to the peer. On a LAN the local address works; for a
     * specific interface override it with -Dcall.udp.host=...
     */
    public String localHost() {
        String override = System.getProperty("call.udp.host");
        if (override != null && !override.isBlank()) return override.trim();
        try {
            // Prefer a real LAN address; getLocalHost() often returns 127.0.0.1.
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface ni = interfaces.nextElement();
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
                Enumeration<InetAddress> addresses = ni.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress addr = addresses.nextElement();
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress() && addr.isSiteLocalAddress()) {
                        return addr.getHostAddress();
                    }
                }
            }
            return InetAddress.getLocalHost().getHostAddress();
        } catch (Exception e) {
            return "127.0.0.1";
        }
    }

    public int localPort() {
        return socket == null ? -1 : socket.getLocalPort();
    }

    /** Starts capture/playback threads. Safe to call twice. */
    public synchronized void start(String remoteHost, int remotePort) throws Exception {
        if (running) return;
        if (remoteHost == null || remoteHost.isBlank() || remotePort < 1 || remotePort > 65535) {
            throw new IllegalArgumentException("Adresse audio du correspondant invalide");
        }
        prepare();
        this.remoteAddress = InetAddress.getByName(remoteHost.trim());
        this.remotePort = remotePort;
        errorReported.set(false);
        muted = false;

        DataLine.Info micInfo = new DataLine.Info(TargetDataLine.class, FORMAT);
        DataLine.Info speakerInfo = new DataLine.Info(SourceDataLine.class, FORMAT);
        if (!AudioSystem.isLineSupported(micInfo)) {
            throw new LineUnavailableException("Microphone non disponible");
        }
        if (!AudioSystem.isLineSupported(speakerInfo)) {
            throw new LineUnavailableException("Haut-parleur non disponible");
        }

        microphone = openMicrophone(micInfo);

        speaker = (SourceDataLine) AudioSystem.getLine(speakerInfo);
        speaker.open(FORMAT, FRAME_BYTES * 8);
        speaker.start();

        running = true;
        captureThread = new Thread(this::captureLoop, "audio-capture");
        captureThread.setDaemon(true);
        playbackThread = new Thread(this::playbackLoop, "audio-playback");
        playbackThread.setDaemon(true);
        captureThread.start();
        playbackThread.start();
    }

    private TargetDataLine openMicrophone(DataLine.Info micInfo) throws LineUnavailableException {
        TargetDataLine line = (TargetDataLine) AudioSystem.getLine(micInfo);
        line.open(FORMAT, FRAME_BYTES * 8);
        line.start();
        return line;
    }

    private void captureLoop() {
        byte[] buffer = new byte[FRAME_BYTES];
        final DataLine.Info micInfo = new DataLine.Info(TargetDataLine.class, FORMAT);
        while (running) {
            int read = -1;
            TargetDataLine mic;
            synchronized (micLock) { mic = microphone; }

            // When muted, fully stop/close the mic capture line (no outgoing audio packets).
            if (muted) {
                if (mic != null) {
                    closeQuietly(mic);
                    synchronized (micLock) {
                        if (microphone == mic) microphone = null;
                    }
                }
                sleepQuietly(40);
                continue;
            }

            // Resume capture when unmuted (without restarting the call).
            if (mic == null) {
                try {
                    TargetDataLine reopened = openMicrophone(micInfo);
                    synchronized (micLock) {
                        // Another thread may have stopped the call; close if no longer running.
                        if (!running) {
                            closeQuietly(reopened);
                            break;
                        }
                        microphone = reopened;
                        mic = reopened;
                    }
                } catch (Exception e) {
                    if (running) report("Microphone indisponible: " + e.getMessage());
                    break;
                }
            }

            try {
                read = mic.read(buffer, 0, buffer.length);
            } catch (RuntimeException e) {
                if (!running) break;
                TargetDataLine current;
                synchronized (micLock) { current = microphone; }
                // Expected when muting/stopping closes the line while read() is blocking.
                if (muted || current != mic) {
                    continue;
                }
                report("Erreur de capture micro: " + e.getMessage());
                break;
            }
            if (read <= 0) continue;
            if (muted) continue; // safety: do not transmit if muted mid-loop
            try {
                DatagramSocket s = socket;
                InetAddress addr = remoteAddress;
                int port = remotePort;
                if (s == null || s.isClosed() || addr == null || port <= 0) continue;
                s.send(new DatagramPacket(buffer, read, addr, port));
            } catch (IOException e) {
                if (running) report("Envoi audio impossible: " + e.getMessage());
                break;
            }
        }
    }

    private void playbackLoop() {
        byte[] buffer = new byte[FRAME_BYTES * 4];
        DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
        while (running) {
            try {
                socket.receive(packet);
                if (packet.getLength() > 0 && speaker != null) {
                    speaker.write(packet.getData(), packet.getOffset(), packet.getLength());
                }
            } catch (SocketTimeoutException ignored) {
                // just checks the running flag
            } catch (IOException e) {
                if (running) report("Reception audio impossible: " + e.getMessage());
                break;
            } catch (RuntimeException e) {
                if (running) report("Lecture audio impossible: " + e.getMessage());
                break;
            }
        }
    }

    /**
     * Mute/unmute the microphone.
     * Muted => capture line is stopped/closed and no audio packets are sent.
     * Unmuted => capture line is reopened by the capture loop (call keeps running).
     */
    public void setMuted(boolean muted) {
        this.muted = muted;
        if (muted) {
            TargetDataLine mic;
            synchronized (micLock) {
                mic = microphone;
                microphone = null;
            }
            closeQuietly(mic);
        }
    }
    public boolean isMuted() { return muted; }
    public boolean isRunning() { return running; }

    /** Stops both directions and releases the UDP port. */
    public void stop() {
        running = false;
        TargetDataLine mic;
        synchronized (micLock) {
            mic = microphone;
            microphone = null;
        }
        closeQuietly(mic);
        closeQuietly(speaker);
        speaker = null;
        DatagramSocket s = socket;
        socket = null;
        if (s != null && !s.isClosed()) s.close();
        joinQuietly(captureThread);
        joinQuietly(playbackThread);
        captureThread = null;
        playbackThread = null;
        remoteAddress = null;
        remotePort = -1;
    }

    private void closeQuietly(DataLine line) {
        if (line == null) return;
        try { line.stop(); } catch (RuntimeException ignored) {}
        try { line.close(); } catch (RuntimeException ignored) {}
    }

    private void joinQuietly(Thread thread) {
        if (thread == null) return;
        try { thread.join(1000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    private static void sleepQuietly(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    private void report(String message) {
        if (!errorReported.compareAndSet(false, true)) return;
        Consumer<String> handler = errorHandler;
        if (handler != null) {
            try { handler.accept(message); } catch (RuntimeException ignored) {}
        }
    }
}

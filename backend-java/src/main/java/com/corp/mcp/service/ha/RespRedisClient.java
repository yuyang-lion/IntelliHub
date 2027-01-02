package com.corp.mcp.service.ha;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;

/**
 * Lightweight zero-dependency Redis RESP2 TCP client built purely on JDK sockets.
 * - Parses standard redis://[:password@]host[:port][/db] (and rediss:// host/port) URIs.
 * - Supports PING, AUTH, SELECT, SET (NX/EX), GET, DEL, GETDEL, EVAL (Lua), PUBLISH, SCAN, and SUBSCRIBE.
 * - Keeps IntelliHub's zero external dependency bloat while supporting real production Redis clusters.
 */
public class RespRedisClient {

    public record RedisEndpoint(String host, int port, String username, String password, int database, boolean tls) {}

    private final RedisEndpoint endpoint;
    private final int connectTimeoutMs;
    private final int readTimeoutMs;
    private final Object cmdLock = new Object();
    private Socket cmdSocket;
    private BufferedInputStream cmdIn;
    private OutputStream cmdOut;

    private final AtomicBoolean subscriberRunning = new AtomicBoolean(false);
    private volatile Socket subSocket;
    private Thread subThread;

    public RespRedisClient(String redisUrl) {
        this(parseUrl(redisUrl), 2000, 2000);
    }

    public RespRedisClient(RedisEndpoint endpoint, int connectTimeoutMs, int readTimeoutMs) {
        this.endpoint = endpoint;
        this.connectTimeoutMs = connectTimeoutMs;
        this.readTimeoutMs = readTimeoutMs;
    }

    public static RedisEndpoint parseUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new IllegalArgumentException("APP_REDIS_URL 不能为空");
        }
        String trimmed = rawUrl.trim();
        if (!trimmed.contains("://")) {
            trimmed = "redis://" + trimmed;
        }
        URI uri = URI.create(trimmed);
        String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "redis";
        if (!"redis".equals(scheme) && !"rediss".equals(scheme)) {
            throw new IllegalArgumentException("不支持的 Redis 协议：" + scheme);
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("Redis 主机地址无效：" + rawUrl);
        }
        int port = uri.getPort() > 0 ? uri.getPort() : 6379;
        String username = null;
        String password = null;
        String userInfo = uri.getUserInfo();
        if (userInfo != null && !userInfo.isEmpty()) {
            int idx = userInfo.indexOf(':');
            if (idx >= 0) {
                String u = userInfo.substring(0, idx);
                String p = userInfo.substring(idx + 1);
                if (!u.isBlank()) username = u;
                if (!p.isEmpty()) password = p;
            } else {
                password = userInfo;
            }
        }
        int db = 0;
        String path = uri.getPath();
        if (path != null && path.length() > 1) {
            try {
                db = Integer.parseInt(path.substring(1).split("/")[0]);
            } catch (NumberFormatException ignored) {
                db = 0;
            }
        }
        return new RedisEndpoint(host, port, username, password, Math.max(0, db), "rediss".equals(scheme));
    }

    public RedisEndpoint getEndpoint() {
        return endpoint;
    }

    public String getSanitizedAddress() {
        return (endpoint.tls() ? "rediss://" : "redis://") + endpoint.host() + ":" + endpoint.port() + "/" + endpoint.database();
    }

    public Object execute(String... args) throws IOException {
        synchronized (cmdLock) {
            try {
                ensureConnected();
                writeCommand(cmdOut, args);
                return readReply(cmdIn);
            } catch (IOException firstErr) {
                closeCommandSocketQuietly();
                // Single reconnect retry for transient half-closed TCP connections
                ensureConnected();
                writeCommand(cmdOut, args);
                return readReply(cmdIn);
            }
        }
    }

    public String ping() throws IOException {
        Object res = execute("PING");
        return res != null ? String.valueOf(res) : "";
    }

    public boolean setNxEx(String key, String value, long ttlSeconds) throws IOException {
        Object res = execute("SET", key, value, "NX", "EX", String.valueOf(Math.max(1L, ttlSeconds)));
        return "OK".equalsIgnoreCase(String.valueOf(res));
    }

    public void setEx(String key, String value, long ttlSeconds) throws IOException {
        execute("SET", key, value, "EX", String.valueOf(Math.max(1L, ttlSeconds)));
    }

    public String get(String key) throws IOException {
        Object res = execute("GET", key);
        return res != null ? String.valueOf(res) : null;
    }

    public long del(String key) throws IOException {
        Object res = execute("DEL", key);
        return res instanceof Number n ? n.longValue() : 0L;
    }

    /**
     * Atomic get-and-delete via Lua script (works on Redis 5/6/7+, even before Redis 6.2 GETDEL).
     */
    public String getDelAtomic(String key) throws IOException {
        String lua = "local v = redis.call('GET', KEYS[1]); if v then redis.call('DEL', KEYS[1]); end; return v";
        Object res = execute("EVAL", lua, "1", key);
        return res != null ? String.valueOf(res) : null;
    }

    /**
     * Atomic sliding-window rate limit using Redis Sorted Set + Lua.
     * Returns [allowed(1/0), currentCount, retryAfterMs].
     */
    public long[] evalSlidingWindowRateLimit(String key, long nowMs, long windowMs, int maxRequests, String memberId) throws IOException {
        String lua = "local k=KEYS[1]; local now=tonumber(ARGV[1]); local win=tonumber(ARGV[2]); " +
                "local lim=tonumber(ARGV[3]); local mem=ARGV[4]; " +
                "redis.call('ZREMRANGEBYSCORE', k, '-inf', now - win); " +
                "local cnt=redis.call('ZCARD', k); " +
                "if cnt < lim then " +
                "  redis.call('ZADD', k, now, mem); " +
                "  redis.call('PEXPIRE', k, win + 2000); " +
                "  return {1, cnt + 1, 0}; " +
                "else " +
                "  local oldest=redis.call('ZRANGE', k, 0, 0, 'WITHSCORES'); " +
                "  local retry=win; " +
                "  if oldest and oldest[2] then retry = math.max(50, (tonumber(oldest[2]) + win) - now); end; " +
                "  return {0, cnt, retry}; " +
                "end";
        Object raw = execute("EVAL", lua, "1", key,
                String.valueOf(nowMs), String.valueOf(windowMs), String.valueOf(maxRequests), memberId);
        if (raw instanceof List<?> list && list.size() >= 3) {
            return new long[]{
                    toLong(list.get(0)),
                    toLong(list.get(1)),
                    toLong(list.get(2))
            };
        }
        return new long[]{1L, 1L, 0L};
    }

    public long publish(String channel, String message) throws IOException {
        Object res = execute("PUBLISH", channel, message);
        return res instanceof Number n ? n.longValue() : 0L;
    }

    public List<String> scanKeys(String pattern) throws IOException {
        List<String> keys = new ArrayList<>();
        String cursor = "0";
        int guard = 0;
        do {
            Object raw = execute("SCAN", cursor, "MATCH", pattern, "COUNT", "100");
            if (!(raw instanceof List<?> pair) || pair.size() < 2) break;
            cursor = String.valueOf(pair.get(0));
            if (pair.get(1) instanceof List<?> batch) {
                for (Object item : batch) {
                    if (item != null) keys.add(String.valueOf(item));
                }
            }
            guard++;
        } while (!"0".equals(cursor) && guard < 20);
        return keys;
    }

    /**
     * Starts a dedicated background subscriber daemon listening on a Redis Pub/Sub channel.
     */
    public void startSubscriber(String channel, BiConsumer<String, String> onMessage) {
        if (!subscriberRunning.compareAndSet(false, true)) return;
        subThread = new Thread(() -> {
            long backoffMs = 1000L;
            while (subscriberRunning.get()) {
                Socket s = null;
                try {
                    s = openSocket(0); // blocking read for pubsub messages
                    subSocket = s;
                    BufferedInputStream in = new BufferedInputStream(s.getInputStream());
                    OutputStream out = s.getOutputStream();
                    handshake(in, out);
                    writeCommand(out, "SUBSCRIBE", channel);
                    backoffMs = 1000L;
                    while (subscriberRunning.get()) {
                        Object reply = readReply(in);
                        if (reply instanceof List<?> arr && arr.size() >= 3) {
                            String kind = String.valueOf(arr.get(0));
                            if ("message".equalsIgnoreCase(kind)) {
                                String ch = String.valueOf(arr.get(1));
                                String payload = arr.get(2) != null ? String.valueOf(arr.get(2)) : "";
                                try {
                                    onMessage.accept(ch, payload);
                                } catch (Exception ignored) {}
                            }
                        }
                    }
                } catch (Exception ignored) {
                    if (!subscriberRunning.get()) break;
                    try {
                        Thread.sleep(backoffMs);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                    backoffMs = Math.min(15_000L, backoffMs * 2);
                } finally {
                    closeQuietly(s);
                }
            }
        }, "intellihub-redis-pubsub");
        subThread.setDaemon(true);
        subThread.start();
    }

    public void close() {
        subscriberRunning.set(false);
        closeQuietly(subSocket);
        if (subThread != null) subThread.interrupt();
        synchronized (cmdLock) {
            closeCommandSocketQuietly();
        }
    }

    private void ensureConnected() throws IOException {
        if (cmdSocket != null && cmdSocket.isConnected() && !cmdSocket.isClosed()) {
            return;
        }
        Socket s = openSocket(readTimeoutMs);
        BufferedInputStream in = new BufferedInputStream(s.getInputStream());
        OutputStream out = s.getOutputStream();
        try {
            handshake(in, out);
            this.cmdSocket = s;
            this.cmdIn = in;
            this.cmdOut = out;
        } catch (IOException e) {
            closeQuietly(s);
            throw e;
        }
    }

    private Socket openSocket(int soTimeout) throws IOException {
        Socket s = endpoint.tls()
                ? javax.net.ssl.SSLSocketFactory.getDefault().createSocket()
                : new Socket();
        s.connect(new InetSocketAddress(endpoint.host(), endpoint.port()), connectTimeoutMs);
        s.setSoTimeout(soTimeout);
        s.setTcpNoDelay(true);
        return s;
    }

    private void handshake(BufferedInputStream in, OutputStream out) throws IOException {
        if (endpoint.password() != null && !endpoint.password().isEmpty()) {
            if (endpoint.username() != null && !endpoint.username().isBlank()) {
                writeCommand(out, "AUTH", endpoint.username(), endpoint.password());
            } else {
                writeCommand(out, "AUTH", endpoint.password());
            }
            readReply(in);
        }
        if (endpoint.database() > 0) {
            writeCommand(out, "SELECT", String.valueOf(endpoint.database()));
            readReply(in);
        }
    }

    private void closeCommandSocketQuietly() {
        closeQuietly(cmdSocket);
        cmdSocket = null;
        cmdIn = null;
        cmdOut = null;
    }

    private static void closeQuietly(Socket s) {
        if (s != null) {
            try { s.close(); } catch (Exception ignored) {}
        }
    }

    private static void writeCommand(OutputStream out, String... args) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream(128);
        buf.write(("*" + args.length + "\r\n").getBytes(StandardCharsets.UTF_8));
        for (String arg : args) {
            byte[] b = (arg != null ? arg : "").getBytes(StandardCharsets.UTF_8);
            buf.write(("$" + b.length + "\r\n").getBytes(StandardCharsets.UTF_8));
            buf.write(b);
            buf.write('\r');
            buf.write('\n');
        }
        out.write(buf.toByteArray());
        out.flush();
    }

    private static Object readReply(BufferedInputStream in) throws IOException {
        int prefix = in.read();
        if (prefix == -1) throw new EOFException("Redis connection closed");
        return switch (prefix) {
            case '+' -> readLine(in);
            case '-' -> throw new IOException("Redis error: " + readLine(in));
            case ':' -> Long.parseLong(readLine(in));
            case '$' -> {
                int len = Integer.parseInt(readLine(in));
                if (len < 0) yield null;
                byte[] bytes = in.readNBytes(len);
                if (bytes.length < len) throw new EOFException("Truncated Redis bulk string");
                // consume trailing \r\n
                in.read();
                in.read();
                yield new String(bytes, StandardCharsets.UTF_8);
            }
            case '*' -> {
                int count = Integer.parseInt(readLine(in));
                if (count < 0) yield null;
                List<Object> arr = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    arr.add(readReply(in));
                }
                yield arr;
            }
            default -> throw new IOException("Unexpected RESP2 prefix: " + (char) prefix);
        };
    }

    private static String readLine(BufferedInputStream in) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream(64);
        int prev = -1;
        while (true) {
            int cur = in.read();
            if (cur == -1) throw new EOFException("Unexpected EOF while reading RESP2 line");
            if (prev == '\r' && cur == '\n') {
                byte[] all = baos.toByteArray();
                return new String(all, 0, Math.max(0, all.length - 1), StandardCharsets.UTF_8);
            }
            baos.write(cur);
            prev = cur;
        }
    }

    private static long toLong(Object o) {
        if (o instanceof Number n) return n.longValue();
        try { return Long.parseLong(String.valueOf(o)); } catch (Exception e) { return 0L; }
    }
}

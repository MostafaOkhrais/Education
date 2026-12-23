package tech.thamara.classroom;

import static org.junit.Assert.*;

import android.app.Application;
import android.content.pm.ApplicationInfo;

import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import java.io.*;
import java.net.*;
import java.util.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PingTest {
    ServerSocket srv;
    final List<String> got = Collections.synchronizedList(new ArrayList<>());
    volatile int status = 204;
    Application app;

    @Before public void up() throws Exception {
        MainActivity.skipNetwork = true;
        app = RuntimeEnvironment.getApplication();
        app.getApplicationInfo().flags &= ~ApplicationInfo.FLAG_DEBUGGABLE;   // زي نسخة release
        srv = new ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"));
        Ping.url = "http://127.0.0.1:" + srv.getLocalPort() + "/api/ping";
        Thread t = new Thread(() -> {
            while (true) try (Socket c = srv.accept()) {
                InputStream in = c.getInputStream();
                StringBuilder s = new StringBuilder();
                while (s.indexOf("\r\n\r\n") < 0 || !s.toString().endsWith("}")) { int b = in.read(); if (b < 0) break; s.append((char) b); }
                got.add(s.toString());
                c.getOutputStream().write(("HTTP/1.1 " + status + " X\r\nContent-Length: 0\r\nConnection: close\r\n\r\n").getBytes());
            } catch (IOException e) { if (srv.isClosed()) return; }
        });
        t.setDaemon(true);
        t.start();
    }

    @After public void down() throws Exception { srv.close(); }

    static void idle() throws Exception { Thread.sleep(700); }

    @Test public void oncePerDayFromRealLifecycle() throws Exception {
        ActivityController<MainActivity> a = Robolectric.buildActivity(MainActivity.class).setup();
        idle();
        assertEquals(1, got.size());
        String r = got.get(0), body = r.substring(r.indexOf("\r\n\r\n") + 4), head = r.toLowerCase();
        assertTrue(r.startsWith("POST /api/ping "));
        assertTrue(head.contains("content-type: application/json\r\n"));
        assertTrue(head.contains("user-agent: app\r\n"));
        assertFalse(head.contains("cookie") || head.contains("authorization"));
        assertTrue(body, body.matches("\\{\"app\":\"jamiati-tasks\",\"id\":\"[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}\",\"platform\":\"android\",\"version\":\"[A-Za-z0-9.-]{1,20}\"\\}"));
        a.pause().stop().restart().start().resume();   // رجع من الخلفية بنفس اليوم
        idle();
        assertEquals(1, got.size());
        Ping.prefs(app).edit().putString("day", "2020-01-01").commit();   // يوم جديد
        a.pause().stop().restart().start().resume();
        idle();
        assertEquals(2, got.size());
        assertEquals(body, got.get(1).substring(got.get(1).indexOf("\r\n\r\n") + 4));   // نفس الرقم
    }

    @Test public void failureIsSilentAndRetried() throws Exception {
        status = 500;
        ActivityController<MainActivity> a = Robolectric.buildActivity(MainActivity.class).setup();
        idle();
        assertEquals(1, got.size());
        assertEquals("", Ping.prefs(app).getString("day", ""));
        status = 204;
        a.pause().stop().restart().start().resume();
        idle();
        assertEquals(2, got.size());
        assertEquals(Ping.today(), Ping.prefs(app).getString("day", ""));
    }

    @Test public void debugNeverSends() throws Exception {
        app.getApplicationInfo().flags |= ApplicationInfo.FLAG_DEBUGGABLE;
        Robolectric.buildActivity(MainActivity.class).setup();
        idle();
        assertEquals(0, got.size());
    }
}

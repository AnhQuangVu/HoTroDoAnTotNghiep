package vn.edu.hou.fit.doan.tracuu;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class AiClientTest {
    @Test
    void loiLienTiepThiTamNgungGoi() throws Exception {
        var calls = new AtomicInteger();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", x -> {
            calls.incrementAndGet();
            x.sendResponseHeaders(500, -1);
            x.close();
        });
        server.start();
        try {
            var ai = new AiClient("http://127.0.0.1:" + server.getAddress().getPort(), "", "m", "", 5);
            for (int i = 0; i < 6; i++) assertTrue(ai.chat("a", "b").isEmpty());
            assertEquals(3, calls.get());
        } finally {
            server.stop(0);
        }
    }
}

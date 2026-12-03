package com.prabhatech.videoanalytics.dahua.dss;

import com.prabhatech.videoanalytics.dahua.DahuaProperties;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class DssLiveRelayTest {
    private final byte[] flv = "FLV test bytes".getBytes(StandardCharsets.US_ASCII);
    private HttpServer media;
    private DssHttpClient client;

    @BeforeEach
    void startMediaServer() throws IOException {
        media = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        media.createContext("/video", exchange -> {
            try (exchange) {
                exchange.sendResponseHeaders(200, flv.length);
                exchange.getResponseBody().write(flv);
            }
        });
        media.createContext("/redirect", exchange -> {
            try (exchange) {
                exchange.getResponseHeaders().set("Location", "/video");
                exchange.sendResponseHeaders(302, -1);
            }
        });
        media.start();

        DahuaProperties properties = new DahuaProperties();
        properties.setBaseUrl(url("").toString());
        client = new DssHttpClient(properties);
    }

    @AfterEach
    void stopMediaServer() {
        if (media != null) {
            media.stop(0);
        }
    }

    @Test
    void relaysMediaBytesWithoutCaching() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        client.relayLiveFlv(url("/video"), response);
        assertEquals(200, response.getStatus());
        assertEquals("video/x-flv", response.getContentType());
        assertEquals("no-store", response.getHeader("Cache-Control"));
        assertArrayEquals(flv, response.getContentAsByteArray());
    }

    @Test
    void rejectsRedirectsFromTheMediaServer() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        client.relayLiveFlv(url("/redirect"), response);
        assertEquals(502, response.getStatus());
        assertEquals(0, response.getContentAsByteArray().length);
    }

    private URI url(String path) {
        return URI.create("http://127.0.0.1:" + media.getAddress().getPort() + path);
    }
}

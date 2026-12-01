package com.springlab.labs.transaction;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

final class SeminarBodyRequest extends HttpServletRequestWrapper {
    private final ServletInputStream stream;

    SeminarBodyRequest(HttpServletRequest request, byte[] body) {
        super(request);
        ByteArrayInputStream bytes = new ByteArrayInputStream(body);
        stream = new ServletInputStream() {
            @Override
            public int read() {
                return bytes.read();
            }

            @Override
            public int read(byte[] buffer, int offset, int length) {
                return bytes.read(buffer, offset, length);
            }

            @Override
            public boolean isFinished() {
                return bytes.available() == 0;
            }

            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public void setReadListener(ReadListener listener) {
                throw new IllegalStateException("Seminar endpoints are synchronous");
            }
        };
    }

    @Override
    public ServletInputStream getInputStream() {
        return stream;
    }

    @Override
    public BufferedReader getReader() {
        var charset = getCharacterEncoding() == null
                ? StandardCharsets.UTF_8 : java.nio.charset.Charset.forName(getCharacterEncoding());
        return new BufferedReader(new InputStreamReader(stream, charset));
    }
}

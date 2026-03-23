package com.claudereview.diff;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpResponse;

class HttpUtil {
    static final HttpClient CLIENT = HttpClient.newHttpClient();

    static void checkStatus(HttpResponse<String> resp, String context) throws IOException {
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new IOException(context + " failed (" + resp.statusCode() + "): " + resp.body());
        }
    }
}

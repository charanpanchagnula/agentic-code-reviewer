package com.claudereview.agent;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class Templates {
    public static String load(FocusArea focus) {
        return load(focus.templateName());
    }

    public static String load(String name) {
        String path = "/templates/" + name;
        try (InputStream in = Templates.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("Template not found: " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Cannot load template: " + path, e);
        }
    }
}

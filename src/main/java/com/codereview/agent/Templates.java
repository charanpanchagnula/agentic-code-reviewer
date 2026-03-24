package com.codereview.agent;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Loads prompt templates from the classpath {@code /templates/} directory.
 */
public class Templates {
    /**
     * Loads the prompt template associated with the given focus area.
     *
     * @param focus the focus area whose template should be loaded
     * @return the template content as a UTF-8 string
     * @throws IllegalStateException if the template resource cannot be found or read
     */
    public static String load(FocusArea focus) {
        return load(focus.templateName());
    }

    /**
     * Loads a named template from the classpath.
     *
     * @param name the filename relative to {@code /templates/} (e.g. {@code "verifier.md"})
     * @return the template content as a UTF-8 string
     * @throws IllegalStateException if the template resource cannot be found or read
     */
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

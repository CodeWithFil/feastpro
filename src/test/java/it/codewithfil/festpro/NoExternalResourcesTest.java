package it.codewithfil.festpro;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Acceptance criterion: everything works with the router unplugged from the internet, so nothing is loaded from it. */
class NoExternalResourcesTest {

    private static final List<Path> ROOTS = List.of(Path.of("src/main/resources/templates"),
            Path.of("src/main/resources/static"), Path.of("docs/manual"));

    /** A URL in a place a browser fetches on its own: src, href, url(...), @import, or a protocol-relative form. */
    private static final Pattern FETCHED = Pattern.compile(
            "(?:\\b(?:src|href|action|data|poster)\\s*=\\s*[\"']?\\s*(?:https?:)?//|url\\(\\s*[\"']?\\s*(?:https?:)?//|@import\\s+(?:url\\()?\\s*[\"']?\\s*(?:https?:)?//)",
            Pattern.CASE_INSENSITIVE);

    private static List<Path> files() throws IOException {
        var found = new ArrayList<Path>();
        for (var root : ROOTS) {
            try (Stream<Path> walk = Files.walk(root)) {
                walk.filter(Files::isRegularFile).filter(p -> p.toString().matches(".*\\.(html|css|js|svg)$"))
                        .forEach(found::add);
            }
        }
        return found;
    }

    @Test
    void templates_staticAndManual_haveNoExternalUrls() throws Exception {
        var offenders = new ArrayList<String>();
        for (var file : files()) {
            var text = Files.readString(file);
            var matcher = FETCHED.matcher(text);
            if (matcher.find()) {
                offenders.add(file + ": " + text.substring(matcher.start(), Math.min(text.length(), matcher.end() + 40)));
            }
        }

        assertThat(offenders).isEmpty();
    }

    @Test
    void noFontOrScriptFromInternet() throws Exception {
        var offenders = new ArrayList<String>();
        for (var file : files()) {
            var text = Files.readString(file).toLowerCase();
            for (var host : List.of("fonts.googleapis.com", "fonts.gstatic.com", "cdn.jsdelivr.net", "cdnjs.cloudflare.com",
                    "unpkg.com", "ajax.googleapis.com", "code.jquery.com")) {
                if (text.contains(host)) {
                    offenders.add(file + " mentions " + host);
                }
            }
        }

        assertThat(offenders).isEmpty();
    }

    @Test
    void scan_findsTheFilesItShouldRead() throws Exception {
        assertThat(files()).anyMatch(p -> p.toString().endsWith("login.html"))
                .anyMatch(p -> p.toString().endsWith("app.css")).anyMatch(p -> p.toString().endsWith("index.html"));
    }
}

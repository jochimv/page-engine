package pageengine.html;

import java.util.Map;

sealed interface Token {

    record StartTag(String name, Map<String, String> attributes) implements Token {
    }

    record EndTag(String name) implements Token {
    }

    record Characters(String text) implements Token {
    }
}

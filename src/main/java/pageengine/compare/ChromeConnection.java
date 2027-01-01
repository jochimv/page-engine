package pageengine.compare;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Sends commands to a page in Chrome and waits for the answers. Both are JSON texts. */
final class ChromeConnection {

    private static final int TIMEOUT_SECONDS = 30;

    private final WebSocket socket;
    private final BlockingQueue<String> messages;
    private int lastId;

    private ChromeConnection(WebSocket socket, BlockingQueue<String> messages) {
        this.socket = socket;
        this.messages = messages;
    }

    static ChromeConnection open(URI address) {
        BlockingQueue<String> messages = new LinkedBlockingQueue<>();
        WebSocket socket = HttpClient.newHttpClient().newWebSocketBuilder()
                .buildAsync(address, new MessageCollector(messages)).join();
        return new ChromeConnection(socket, messages);
    }

    private static final class MessageCollector implements WebSocket.Listener {

        private final BlockingQueue<String> messages;
        private final StringBuilder message = new StringBuilder();

        MessageCollector(BlockingQueue<String> messages) {
            this.messages = messages;
        }

        @Override
        public CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
            message.append(data);
            if (last) {
                messages.add(message.toString());
                message.setLength(0);
            }
            socket.request(1);
            return null;
        }
    }

    /** @param parameters the content of a JSON object, without its braces */
    String send(String method, String parameters) throws IOException, InterruptedException {
        int id = ++lastId;
        socket.sendText("{\"id\":%d,\"method\":\"%s\",\"params\":{%s}}".formatted(id, method, parameters), true).join();
        String answer = waitFor("{\"id\":" + id + ",", method);
        if (answer.startsWith("\"error\"", answer.indexOf(',') + 1) || answer.contains("\"exceptionDetails\"")) {
            throw new IOException("Chrome refused " + method + ": " + answer);
        }
        return answer;
    }

    void sendAndWaitFor(String event, String method, String parameters) throws IOException, InterruptedException {
        messages.clear();
        send(method, parameters);
        waitFor("{\"method\":\"" + event + "\"", method);
    }

    private String waitFor(String start, String method) throws IOException, InterruptedException {
        while (true) {
            String message = messages.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (message == null) {
                throw new IOException("Chrome did not answer " + method + " within " + TIMEOUT_SECONDS + " seconds");
            }
            if (message.startsWith(start)) {
                return message;
            }
        }
    }

    /** Finds a string value in an answer. Only for values that contain no quotes. */
    static String stringIn(String answer, String name) throws IOException {
        String prefix = "\"" + name + "\":\"";
        int start = answer.indexOf(prefix);
        if (start < 0) {
            throw new IOException("The answer of Chrome has no \"" + name + "\": " + answer);
        }
        start += prefix.length();
        return answer.substring(start, answer.indexOf('"', start));
    }

    void close() {
        socket.abort();
    }
}

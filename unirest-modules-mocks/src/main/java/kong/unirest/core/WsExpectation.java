package kong.unirest.core;

public class WsExpectation {
    private final Headers headers = new Headers();
    private final Path path;
    private int thenRerturn = 200;

    public WsExpectation(String url) {
            this.path = new Path(url);
    }

    public WsExpectation header(String key, String value) {
        this.headers.add(key, value);
        return this;
    }

    public WsExpectation queryString(String key, String value) {
        path.queryString(key,value);
        return this;
    }

    public WsExpectation thenReturn() {
        thenRerturn = 200;
        return this;
    }

    public WsExpectation thenReturn(int i) {
        thenRerturn = i;
        return this;
    }

    public boolean matches(WebSocketRequest request) {
        return false;
    }
}

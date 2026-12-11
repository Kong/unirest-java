/**
 * The MIT License
 *
 * Copyright for portions of unirest-java are held by Kong Inc (c) 2013.
 *
 * Permission is hereby granted, free of charge, to any person obtaining
 * a copy of this software and associated documentation files (the
 * "Software"), to deal in the Software without restriction, including
 * without limitation the rights to use, copy, modify, merge, publish,
 * distribute, sublicense, and/or sell copies of the Software, and to
 * permit persons to whom the Software is furnished to do so, subject to
 * the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF
 * MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE
 * LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION
 * OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION
 * WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */

package kong.unirest.core.java;

import kong.unirest.core.Config;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.*;
import java.net.Authenticator.RequestorType;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class JavaClientBuilderTest {

    private JavaClientBuilder builder;

    @BeforeEach
    void setUp(){
        builder = new JavaClientBuilder();
    }

    @Test
    void cookieHandlingIsOffByDefault(){
        assertThat(builder.apply(new Config()).cookieHandler())
                .isEmpty();
    }

    @Test
    void canSetOwnCookieHandler() {
        var handler = mock(CookieHandler.class);
        var config = new Config().cookieHandling(handler);

        assertThat(builder.apply(config).cookieHandler())
                .isEqualTo(Optional.of(handler));

    }

    @Test
    void proxyCredentialsAnswerProxyChallenges() throws Exception {
        var auth = proxyAuthenticator();

        var creds = challenge(auth, "proxy.example", RequestorType.PROXY);

        assertThat(creds.getUserName()).isEqualTo("proxyuser");
        assertThat(creds.getPassword()).isEqualTo("proxypass".toCharArray());
    }

    @Test
    void proxyCredentialsAreNotGivenToServers() throws Exception {
        var auth = proxyAuthenticator();

        assertThat(challenge(auth, "evil.example", RequestorType.SERVER)).isNull();
    }

    private Authenticator proxyAuthenticator() {
        var config = new Config().proxy("proxy.example", 3128, "proxyuser", "proxypass");
        return new JavaClientBuilder().apply(config).authenticator().get();
    }

    private PasswordAuthentication challenge(Authenticator auth, String host, RequestorType type) throws Exception {
        return auth.requestPasswordAuthenticationInstance(host, null, 80, "http", "realm", "Basic",
                URI.create("http://" + host + "/").toURL(), type);
    }
}

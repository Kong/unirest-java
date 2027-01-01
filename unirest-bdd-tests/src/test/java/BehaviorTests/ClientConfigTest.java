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

package BehaviorTests;

import kong.unirest.core.Unirest;
import kong.unirest.core.UnirestConfigException;
import org.junit.jupiter.api.Test;

import java.net.Authenticator;
import java.util.concurrent.Executor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClientConfigTest extends BddTest {
    @Test
    void cannotChangeClientBuilderSettingsAfterRequest() {
        var initial = Unirest.get(MockServer.GET).asEmpty();
        assertThat(initial.getStatus()).isEqualTo(200);

        var executor = (Executor) Runnable::run;
        var authenticator = new Authenticator() { };

        assertThatThrownBy(() -> Unirest.config().executor(executor))
                .isInstanceOf(UnirestConfigException.class)
                .hasMessageStartingWith("Http Clients are already built");
        assertThatThrownBy(() -> Unirest.config().useSystemProperties(true))
                .isInstanceOf(UnirestConfigException.class)
                .hasMessageStartingWith("Http Clients are already built");
        assertThatThrownBy(() -> Unirest.config().authenticator(authenticator))
                .isInstanceOf(UnirestConfigException.class)
                .hasMessageStartingWith("Http Clients are already built");
    }

    @Test
    void canChangeClientBuilderSettingsAfterReset() {
        Unirest.get(MockServer.GET).asEmpty();
        Unirest.config().reset();

        var executor = (Executor) Runnable::run;
        var authenticator = new Authenticator() { };

        Unirest.config()
                .executor(executor)
                .useSystemProperties(true)
                .authenticator(authenticator);

        var response = Unirest.get(MockServer.GET).asEmpty();
        assertThat(response.getStatus()).isEqualTo(200);
    }
}

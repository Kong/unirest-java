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

package kong.unirest.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.net.ssl.SSLContext;
import java.net.Authenticator;
import java.net.CookieManager;
import java.security.KeyStore;
import java.time.Duration;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

@ExtendWith(MockitoExtension.class)
class ConfigTest {

    @InjectMocks
    private Config config;

    @Test
    void shouldKeepConnectionTimeOutDefault(){
        assertEquals(Config.DEFAULT_CONNECT_TIMEOUT, config.getConnectionTimeout());
    }

    @Test
    void willRebuildIfEmpty() {
        assertSame(config.getClient(), config.getClient());
    }

    @Test
    void settingTTl() {
        assertEquals(-1, config.getTTL());

        assertEquals(4, config.connectionTTL(4200, TimeUnit.MILLISECONDS).getTTL());
        assertEquals(252000, config.connectionTTL(4200, TimeUnit.MINUTES).getTTL());

        assertEquals(4, config.connectionTTL(Duration.ofMillis(4300)).getTTL());
        assertEquals(258000, config.connectionTTL(Duration.ofMinutes(4300)).getTTL());
    }

    @Test
    void provideYourOwnClientBuilder() {
        Client cli = mock(Client.class);

        config.httpClient(c -> cli);

        assertSame(cli, config.getClient());
    }

    @Test
    void canDisableGZipencoding() {
        assertTrue(config.isRequestCompressionOn());
        config.requestCompression(false);
        assertFalse(config.isRequestCompressionOn());

    }

    @Test
    void canSetProxyViaSetter() {
        config.proxy(new Proxy("localhost", 8080, "ryan", "password"));
        assertProxy("localhost", 8080, "ryan", "password");

        config.proxy("local2", 8888);
        assertProxy("local2", 8888, null, null);

        config.proxy("local3", 7777, "barb", "12345");
        assertProxy("local3", 7777, "barb", "12345");
    }

    @Test
    void cannotConfigASslContextIfAKeystoreIsPresent() {
        KeyStore store = mock(KeyStore.class);
        SSLContext context = mock(SSLContext.class);

        config.clientCertificateStore(store, "foo");

        UnirestConfigException ex = assertThrows(UnirestConfigException.class, () -> config.sslContext(context));
        assertEquals("You may only configure a SSLContext OR a Keystore, but not both", ex.getMessage());
    }

    @Test
    void cannotConfigAKeyStoreIfASSLContextIsPresent() {
        KeyStore store = mock(KeyStore.class);
        SSLContext context = mock(SSLContext.class);

        config.sslContext(context);

        UnirestConfigException ex1 = assertThrows(UnirestConfigException.class, () -> config.clientCertificateStore(store, "foo"));
        assertEquals("You may only configure a SSLContext OR a Keystore, but not both", ex1.getMessage());

        UnirestConfigException ex = assertThrows(UnirestConfigException.class, () -> config.clientCertificateStore("/a/path/file.pk12", "foo"));
        assertEquals("You may only configure a SSLContext OR a Keystore, but not both", ex.getMessage());
    }

    @Test
    void canSetYourOwnCookieManager() {
        var manager = new CookieManager();

        config.cookieHandling(manager);

        assertSame(manager, config.getCookieHandler());
    }

    @Test
    void clearingOptionsRestoresCookieMetricAndEncodingDefaults() {
        config.cookieHandling(new CookieManager())
                .cookieSpec(CookieSpecs.STANDARD)
                .setDefaultResponseEncoding("ISO-8859-1")
                .instrumentWith(mock(UniMetric.class));

        config.reset(true);

        assertNull(config.getCookieHandler());
        assertNull(config.getCookieSpec());
        assertEquals("UTF-8", config.getDefaultResponseEncoding());
        assertEquals(NoopMetric.class, config.getMetric().getClass());
    }

    @Test
    void canSetCookieHandler() {
        config.cookieHandling(new CookieManager());

    }

    private void assertCookieConfigConflict(Executable e) {
        var ex = assertThrows(UnirestConfigException.class, e);
        assertEquals("You may only configure a CookieManager OR a CookieStore/CookiePolicy, but not both",
                ex.getMessage());
    }

    @Test
    void cannotChangeTlsSettingsOnceTheClientIsBuilt() {
        KeyStore store = mock(KeyStore.class);
        SSLContext context = mock(SSLContext.class);
        config.verifySsl(false);
        config.getClient();

        assertClientsAlreadyBuilt(() -> config.verifySsl(true));
        assertClientsAlreadyBuilt(() -> config.sslContext(context));
        assertClientsAlreadyBuilt(() -> config.clientCertificateStore(store, "foo"));
        assertClientsAlreadyBuilt(() -> config.clientCertificateStore("/a/path/file.pk12", "foo"));
        assertClientsAlreadyBuilt(() -> config.protocols("TLSv1.3"));
        assertClientsAlreadyBuilt(() -> config.ciphers("TLS_AES_256_GCM_SHA384"));

        assertFalse(config.isVerifySsl());
        assertNull(config.getSslContext());
        assertNull(config.getKeystore());
        assertNull(config.getProtocols());
        assertNull(config.getCiphers());
    }

    @Test
    void canChangeTlsSettingsAfterAReset() {
        config.verifySsl(false);
        config.getClient();
        config.reset();

        config.verifySsl(true)
                .protocols("TLSv1.3")
                .ciphers("TLS_AES_256_GCM_SHA384");

        assertTrue(config.isVerifySsl());
        assertArrayEquals(new String[]{"TLSv1.3"}, config.getProtocols());
        assertArrayEquals(new String[]{"TLS_AES_256_GCM_SHA384"}, config.getCiphers());
    }

    @Test
    void cannotChangeExecutorOnceTheClientIsBuilt() {
        var executor = mock(Executor.class);
        config.getClient();

        assertThatThrownBy(() -> config.executor(executor))
                .isInstanceOf(UnirestConfigException.class)
                .hasMessageStartingWith("Http Clients are already built");
        assertThatThrownBy(() -> config.executor(null))
                .isInstanceOf(UnirestConfigException.class)
                .hasMessageStartingWith("Http Clients are already built");

        assertNull(config.getCustomExecutor());
    }

    @Test
    void cannotChangeUseSystemPropertiesOnceTheClientIsBuilt() {
        config.getClient();

        assertThatThrownBy(() -> config.useSystemProperties(true))
                .isInstanceOf(UnirestConfigException.class)
                .hasMessageStartingWith("Http Clients are already built");
        assertThatThrownBy(() -> config.useSystemProperties(false))
                .isInstanceOf(UnirestConfigException.class)
                .hasMessageStartingWith("Http Clients are already built");

        assertFalse(config.useSystemProperties());
    }

    @Test
    void cannotChangeAuthenticatorOnceTheClientIsBuilt() {
        var authenticator = mock(Authenticator.class);
        config.getClient();

        assertThatThrownBy(() -> config.authenticator(authenticator))
                .isInstanceOf(UnirestConfigException.class)
                .hasMessageStartingWith("Http Clients are already built");
        assertThatThrownBy(() -> config.authenticator(null))
                .isInstanceOf(UnirestConfigException.class)
                .hasMessageStartingWith("Http Clients are already built");

        assertNull(config.getAuthenticator());
    }

    @Test
    void canChangeClientBuilderSettingsAfterAReset() {
        var executor = mock(Executor.class);
        var authenticator = mock(Authenticator.class);
        config.getClient();
        config.reset();

        config.executor(executor)
                .useSystemProperties(true)
                .authenticator(authenticator);

        assertSame(executor, config.getCustomExecutor());
        assertTrue(config.useSystemProperties());
        assertSame(authenticator, config.getAuthenticator());
    }

    @Test
    void isRunningIfStandardClientIsRunning() {
        assertFalse(config.isRunning());
        config.getClient();
        assertTrue(config.isRunning());
    }

    @Test
    void isRunningIfAsyncClientIsRunning() {
        assertFalse(config.isRunning());
        config.getClient();
        assertTrue(config.isRunning());
    }

    @Test
    void requestTimeoutCannotBeNegative() {
        config.requestTimeout(null);
        config.requestTimeout(42);

        assertThrows(IllegalArgumentException.class, () -> config.requestTimeout(0));
        assertThrows(IllegalArgumentException.class, () -> config.requestTimeout(-5));
    }

    @Test
    void nullkeyStorePassword(){
        assertThat(config.getKeyStorePassword())
                .isNull();
    }

    @Test
    void disableHostNameVerification() {
        assertNull(System.getProperty(Config.JDK_HTTPCLIENT_DISABLE_HOST_NAME_VERIFICATION));
        config.disableHostNameVerification(true);
        assertEquals("true", System.getProperty(Config.JDK_HTTPCLIENT_DISABLE_HOST_NAME_VERIFICATION));
        config.disableHostNameVerification(false);
        assertEquals("false", System.getProperty(Config.JDK_HTTPCLIENT_DISABLE_HOST_NAME_VERIFICATION));
    }

    private void assertClientsAlreadyBuilt(Executable change) {
        UnirestConfigException ex = assertThrows(UnirestConfigException.class, change);
        assertTrue(ex.getMessage().startsWith("Http Clients are already built"), ex.getMessage());
    }

    private void assertProxy(String host, Integer port, String username, String password) {
        assertEquals(host, config.getProxy().getHost());
        assertEquals(port, config.getProxy().getPort());
        assertEquals(username, config.getProxy().getUsername());
        assertEquals(password, config.getProxy().getPassword());
    }
}
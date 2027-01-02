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

package kong.unirest.cookies;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import java.net.CookiePolicy;
import java.net.CookieStore;
import java.net.HttpCookie;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static kong.unirest.cookies.Bakery.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class BrowserLikeCookieManagerTest {
    BrowserLikeCookieManager manager;

    @BeforeEach
    void setup(){
        manager = new BrowserLikeCookieManager();
    }

    @Test
    void usesTheConfiguredCookiePolicy() throws Exception {
        plantCrossDomainCookie(manager);

        assertThat(cookiesSentTo(manager, "http://bank.example/")).isEmpty();
    }

    @Test
    void acceptsHostOnlyCookieSetByAPublicSuffix() throws Exception {
        manager = new BrowserLikeCookieManager("co.uk"::equals);
        setCookies(manager, "https://co.uk/", "session=abc");

        assertThat(cookiesSentTo(manager, "https://bank.co.uk/")).isEmpty();
        assertThat(cookiesSentTo(manager, "https://co.uk/")).containsExactly("session=abc");
    }

    @Test
    void rejectsPublicSuffixDomainSetByASubdomain() throws Exception {
        manager = new BrowserLikeCookieManager("co.uk"::equals);
        setCookies(manager, "https://bank.co.uk/", "session=abc; Domain=co.uk");

        assertThat(cookiesSentTo(manager, "https://co.uk/")).isEmpty();
        assertThat(cookiesSentTo(manager, "https://bank.co.uk/")).isEmpty();
    }

    @Test
    void publicSuffixDomainFromExactHostBecomesHostOnly() throws Exception {
        manager = new BrowserLikeCookieManager("co.uk"::equals);
        manager.put(URI.create("https://co.uk/"), Map.of("Set-Cookie", List.of(
                "plain=one; Domain=co.uk", "dotted=two; Domain=.co.uk")));

        assertThat(cookiesSentTo(manager, "https://co.uk/")).containsExactlyInAnyOrder("plain=one", "dotted=two");
        assertThat(cookiesSentTo(manager, "https://bank.co.uk/")).isEmpty();
    }

    @Test
    void publicSuffixCookiesArePassedToCustomStoreAsHostOnly() throws Exception {
        var store = mock(CookieStore.class);
        manager = new BrowserLikeCookieManager(store, new BrowserLikeCookiePolicy("co.uk"::equals));
        var uri = URI.create("https://co.uk/");
        manager.put(uri, Map.of("Set-Cookie", List.of("host=one", "explicit=two; Domain=co.uk")));

        var cookies = ArgumentCaptor.forClass(HttpCookie.class);
        verify(store, times(2)).add(eq(uri), cookies.capture());
        assertThat(cookies.getAllValues()).extracting(HttpCookie::getDomain).containsExactly(null, null);
    }

    @ParameterizedTest
    @ValueSource(strings = {
                "session=abc",
                "session=abc; Domain=bank.example",
                "session=abc; Max-Age=60",
                "session=abc; Domain=bank.example; Max-Age=60"
    })
    void cookiesAreNotSentToAHostThatOnlySharesASuffix(String cookie) throws Exception {
        setCookies(manager, "http://bank.example/", cookie);

        assertThat(cookiesSentTo(manager, "http://notbank.example/")).as(cookie).isEmpty();
    }

    @Test
    void cookiesFromAnIpAreNotSentToAnotherIpThatEndsTheSame() throws Exception {
        setCookies(manager, "http://10.0.0.1/", "session=abc");

        assertThat(cookiesSentTo(manager, "http://110.0.0.1/")).isEmpty();
    }

    @Test
    void cookiePathMustMatchAtASlashBoundary() throws Exception {
        setCookies(manager, "https://bank.example/foo", "session=abc; Path=/foo");

        assertThat(cookiesSentTo(manager, "https://bank.example/foo")).containsExactly("session=abc");
        assertThat(cookiesSentTo(manager, "https://bank.example/foo/bar")).containsExactly("session=abc");
        assertThat(cookiesSentTo(manager, "https://bank.example/foobar")).isEmpty();
    }

    @Test
    void ifNoPathIsSetWillSendToAll() throws Exception {
        setCookies(manager, "https://bank.example/foo/bar", "session=abc");

        assertThat(cookiesSentTo(manager, "https://bank.example/foo/bar"))
                .containsExactly("session=abc");

        assertThat(cookiesSentTo(manager, "https://bank.example/foo"))
                .containsExactly("session=abc");
    }

    @Test
    void defaultPathExcludesTrailingSlashFromResponsePath() throws Exception {
        setCookies(manager, "https://bank.example/foo/", "session=abc");

        assertThat(cookiesSentTo(manager, "https://bank.example/foo")).containsExactly("session=abc");
        assertThat(cookiesSentTo(manager, "https://bank.example/foobar")).isEmpty();
    }

    @Test
    void explicitTrailingSlashMatchesDescendantsButNotParent() throws Exception {
        setCookies(manager, "https://bank.example/foo/", "session=abc; Path=/foo/");

        assertThat(cookiesSentTo(manager, "https://bank.example/foo/child")).containsExactly("session=abc");
        assertThat(cookiesSentTo(manager, "https://bank.example/foo")).isEmpty();
    }

    @Test
    void moreSpecificCookiePathsAreSentFirst() throws Exception {
        setCookies(manager, "https://bank.example", "root=one");
        setCookies(manager, "https://bank.example/foo/bar", "nested=two; Path=/foo");

        assertThat(cookiesSentTo(manager, "https://bank.example/foo/bar")).containsExactly("nested=two", "root=one");
        assertThat(cookiesSentTo(manager, "https://bank.example")).containsExactly("root=one");
    }

    @Test
    void invalidCookiePathUsesDefaultPath() throws Exception {
        setCookies(manager, "https://bank.example/foo/bar", "session=abc; Path=relative");

        assertThat(cookiesSentTo(manager, "https://bank.example/foo")).containsExactly("session=abc");
        assertThat(cookiesSentTo(manager, "https://bank.example/foobar")).isEmpty();
    }

    @Test
    void cookiePathsUseTheEncodedRequestPath() throws Exception {
        setCookies(manager, "https://bank.example/foo%2Fbar/page", "session=abc");

        assertThat(cookiesSentTo(manager, "https://bank.example/foo%2Fbar")).containsExactly("session=abc");
        assertThat(cookiesSentTo(manager, "https://bank.example/foo/bar/page")).isEmpty();
        assertThat(cookiesSentTo(manager, "https://bank.example/foo%2Fbarista")).isEmpty();
    }

    @Test
    void pathMatchingAlsoAppliesWithACustomStore() throws Exception {
        CookieStore store = mock(CookieStore.class);
        var cookie = new HttpCookie("session", "abc");
        cookie.setVersion(0);
        cookie.setPath("/foo");
        when(store.get(any())).thenReturn(List.of(cookie));
        manager = new BrowserLikeCookieManager(store, CookiePolicy.ACCEPT_ALL);

        assertThat(cookiesSentTo(manager, "https://bank.example/foo")).containsExactly("session=abc");
        assertThat(cookiesSentTo(manager, "https://bank.example/foobar")).isEmpty();
    }

    @Test
    void requestFilteringStillHonorsSecureHttpOnlyAndPortAttributes() throws Exception {
        CookieStore store = mock(CookieStore.class);
        var secure = new HttpCookie("secure", "yes");
        secure.setVersion(0);
        secure.setPath("/");
        secure.setSecure(true);
        var httpOnly = new HttpCookie("private", "yes");
        httpOnly.setVersion(0);
        httpOnly.setPath("/");
        httpOnly.setHttpOnly(true);
        httpOnly.setPortlist("80,443");
        when(store.get(any())).thenReturn(List.of(secure, httpOnly));
        manager = new BrowserLikeCookieManager(store, CookiePolicy.ACCEPT_ALL);

        assertThat(cookiesSentTo(manager, "https://bank.example/")).containsExactly("secure=yes", "private=yes");
        assertThat(cookiesSentTo(manager, "http://bank.example/")).containsExactly("private=yes");
        assertThat(cookiesSentTo(manager, "https://bank.example:8443/")).containsExactly("secure=yes");
        assertThat(cookiesSentTo(manager, "ftp://bank.example/")).isEmpty();
    }

    @Test
    void maxAgeCookieIsSentWithoutLegacyVersionMetadata() throws Exception {
        setCookies(manager, "https://bank.example/", "s=1; Max-Age=60; Path=/");

        assertThat(cookiesSentTo(manager, "https://bank.example/")).containsExactly("s=1");
    }

    @Test
    void positiveMaxAgeOverridesEarlierExpiredExpires() throws Exception {
        setCookies(manager, "https://bank.example/",
                "session=abc; Expires=Wed, 09 Jun 2021 10:18:14 GMT; Max-Age=3600");

        assertThat(manager.getCookieStore().getCookies()).
                extracting(HttpCookie::getName)
                .containsExactly("session");

        assertThat(manager.getCookieStore().getCookies()).extracting(HttpCookie::getMaxAge).containsExactly(3600L);

        assertThat(cookiesSentTo(manager, "https://bank.example/"))
                .anyMatch(value -> value.startsWith("session="));
    }

    @Test
    void positiveMaxAgeOverridesLaterExpiredExpires() throws Exception {
        setCookies(manager, "https://bank.example/",
                "session=abc; Max-Age=3600; Expires=Wed, 09 Jun 2021 10:18:14 GMT");

        assertThat(manager.getCookieStore().getCookies())
                .extracting(HttpCookie::getName)
                .containsExactly("session");

        assertThat(cookiesSentTo(manager, "https://bank.example/"))
                .anyMatch(value -> value.startsWith("session="));
    }

    @Test
    void negativeMaxAgeImmediatelyDeletesExistingCookie() throws Exception {
        setCookies(manager, "https://bank.example/", "session=original");

        assertThat(cookiesSentTo(manager, "https://bank.example/"))
                .containsExactly("session=original");

        setCookies(manager, "https://bank.example/", "session=expired; Max-Age=-1");

        assertThat(manager.getCookieStore().getCookies()).isEmpty();
        assertThat(cookiesSentTo(manager, "https://bank.example/")).isEmpty();
    }

    @Test
    void negativeMaxAgeOverridesFutureExpires() throws Exception {
        setCookies(manager, "https://bank.example/",
                "session=abc; Expires=Wed, 09 Jun 2140 10:18:14 GMT; Max-Age=-5");

        assertThat(manager.getCookieStore().getCookies()).isEmpty();
    }

    @Test
    void lastMaxAgeAttributeWins() throws Exception {
        setCookies(manager, "https://bank.example/", "session=abc; Max-Age=0; Max-Age=3600");

        assertThat(manager.getCookieStore().getCookies()).extracting(HttpCookie::getName).containsExactly("session");

        setCookies(manager, "https://bank.example/", "session=abc; Max-Age=3600; Max-Age=0");

        assertThat(manager.getCookieStore().getCookies()).isEmpty();
    }

    @Test
    void maxAgeIsAppliedToEachCookieInASetCookie2Header() throws Exception {
        manager.put(URI.create("https://bank.example/"), Map.of("Set-Cookie2",
                List.of("first=\"one,two\"; Version=1; Max-Age=3600, second=two; Version=1; Max-Age=-1")));

        assertThat(manager.getCookieStore().getCookies()).extracting(HttpCookie::getName).containsExactly("first");
    }

    @Test
    void commaInAPersistentCookieValueDoesNotLoseTheCookie() throws Exception {
        setCookies(manager, "https://bank.example/", "crew=Ahab,Starbuck; Secure; Max-Age=3600");

        assertThat(cookiesSentTo(manager, "https://bank.example/")).containsExactly("crew=Ahab,Starbuck");
    }

    @Test
    void commaInACookieValueKeepsItsAttributes() throws Exception {
        setCookies(manager, "https://bank.example/", "crew=Ahab,mate=Starbuck; Secure; HttpOnly; Path=/; Max-Age=3600");

        assertThat(cookiesSentTo(manager, "https://bank.example/")).containsExactly("crew=Ahab,mate=Starbuck");
        assertThat(cookiesSentTo(manager, "http://bank.example/")).isEmpty();
        assertThat(manager.getCookieStore().getCookies()).extracting(HttpCookie::isHttpOnly).containsExactly(true);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "crew=Ahab,__Host-mate=Starbuck; Secure; Path=/; Max-Age=3600",
            "crew=version=1,mate=Starbuck; Secure; Path=/"
    })
    void commaInACookieValueDoesNotAddAnotherCookie(String cookie) throws Exception {
        setCookies(manager, "https://bank.example/", cookie);

        assertThat(manager.getCookieStore().getCookies()).extracting(HttpCookie::getName).containsExactly("crew");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "session=abc; Domain=bank.example",
            "session=abc; Domain=.bank.example",
            "session=abc; Domain=bank.example; Max-Age=60"})
    void cookiesAreStillSentToTheirDomainAndSubdomains(String cookie) throws Exception {
        setCookies(manager, "http://bank.example/", cookie);

        assertThat(cookiesSentTo(manager, "http://bank.example/")).as(cookie).containsExactly("session=abc");
        assertThat(cookiesSentTo(manager, "http://BANK.example/")).as(cookie).containsExactly("session=abc");
        assertThat(cookiesSentTo(manager, "http://www.bank.example/")).as(cookie).containsExactly("session=abc");
    }

    @Test
    void secureCookiesAreNotAcceptedFromAnInsecureResponse() throws Exception {
        setCookies(manager, "http://bank.example/", "session=attacker; Secure");

        assertThat(cookiesSentTo(manager, "https://bank.example/")).isEmpty();
    }

    @Test
    void securePrefixRequiresSecureAttribute() throws Exception {
        setCookies(manager, "https://bank.example/", "__Secure-id=abc");

        assertThat(manager.getCookieStore().getCookies()).isEmpty();
    }

    @Test
    void hostPrefixRequiresSecureAttribute() throws Exception {
        setCookies(manager, "https://bank.example/", "__Host-id=abc; Path=/");

        assertThat(manager.getCookieStore().getCookies()).isEmpty();
    }

    @Test
    void hostPrefixRejectsDomainAttribute() throws Exception {
        setCookies(manager, "https://bank.example/", "__Host-id=abc; Secure; Path=/; Domain=bank.example");

        assertThat(manager.getCookieStore().getCookies()).isEmpty();
    }

    @Test
    void hostPrefixRequiresExplicitRootPath() throws Exception {
        setCookies(manager, "https://bank.example/", "__Host-id=abc; Secure");

        assertThat(manager.getCookieStore().getCookies()).isEmpty();
    }

    @Test
    void hostPrefixRejectsNonRootPath() throws Exception {
        setCookies(manager, "https://bank.example/", "__Host-id=abc; Secure; Path=/account");

        assertThat(manager.getCookieStore().getCookies()).isEmpty();
    }

    @Test
    void validSecurePrefixCookieIsAccepted() throws Exception {
        setCookies(manager, "https://bank.example/", "__Secure-id=abc; Secure");

        assertThat(cookiesSentTo(manager, "https://bank.example/")).containsExactly("__Secure-id=abc");
    }

    @Test
    void validHostPrefixCookieIsAccepted() throws Exception {
        setCookies(manager, "https://bank.example/", "__Host-id=abc; Secure; Path=/");

        assertThat(cookiesSentTo(manager, "https://bank.example/")).containsExactly("__Host-id=abc");
    }

    @ParameterizedTest
    @ValueSource(strings = {"__secure-id=abc", "__HOST-id=abc; Path=/"})
    void cookiePrefixesAreCheckedCaseInsensitively(String cookie) throws Exception {
        setCookies(manager, "https://bank.example/", cookie);

        assertThat(manager.getCookieStore().getCookies()).isEmpty();
    }

    @Test
    void prefixedCookiesFromHttpAreRejectedWithACustomStore() throws Exception {
        CookieStore store = mock(CookieStore.class);
        manager = new BrowserLikeCookieManager(store, CookiePolicy.ACCEPT_ALL);
        setCookies(manager, "http://bank.example/", "__Secure-id=abc; Secure");
        setCookies(manager, "http://bank.example/", "__Host-id=abc; Secure; Path=/");

        verify(store, never()).add(any(), any());
    }

    @Test
    void customPolicyCannotRemoveSecureFromPrefixedCookies() throws Exception {
        manager.setCookiePolicy((uri, cookie) -> {
            cookie.setSecure(false);
            return true;
        });
        setCookies(manager, "https://bank.example/", "__Host-id=abc; Secure; Path=/");

        assertThat(manager.getCookieStore().getCookies()).isEmpty();
    }

    @Test
    void similarCookieNamesAreNotTreatedAsPrefixes() throws Exception {
        setCookies(manager, "https://bank.example/", "__Securely-id=abc");

        assertThat(cookiesSentTo(manager, "https://bank.example/")).containsExactly("__Securely-id=abc");
    }

    @ParameterizedTest
    @ValueSource(strings = {
                "session=attacker",
                "session=attacker; Path=/account",
                "session=attacker; Domain=bank.example",
                "session=attacker; Domain=www.bank.example"
    })
    void anInsecureResponseCannotReplaceASecureCookie(String cookie) throws Exception {
        setCookies(manager, "https://www.bank.example/", "session=abc; Domain=bank.example; Secure");
        setCookies(manager, "http://www.bank.example/account", cookie);

        assertThat(cookiesSentTo(manager, "https://www.bank.example/account"))
                .as(cookie)
                .containsExactly("session=abc");
    }

    @Test
    void secureCookiesStillWorkOverHttps() throws Exception {
        setCookies(manager, "https://bank.example/", "session=abc; Secure");
        setCookies(manager, "http://bank.example/", "lang=en");
        setCookies(manager, "https://bank.example/", "session=def; Secure");

        assertThat(cookiesSentTo(manager, "https://bank.example/"))
                .containsExactlyInAnyOrder("session=def", "lang=en");

        assertThat(cookiesSentTo(manager, "http://bank.example/"))
                .containsExactly("lang=en");
    }

    @Test
    void hostOnlyCookiesAreNotSentToSubdomains() throws Exception {
        setCookies(manager, "http://bank.example/", "session=abc");

        assertThat(cookiesSentTo(manager, "http://bank.example/"))
                .containsExactly("session=abc");

        assertThat(cookiesSentTo(manager, "http://BANK.example/"))
                .containsExactly("session=abc");

        assertThat(cookiesSentTo(manager, "http://www.bank.example/"))
                .isEmpty();
    }

    @Test
    void persistentHostOnlyCookiesAreNotSentToSubdomains() throws Exception {
        setCookies(manager, "http://bank.example/", "session=abc; Max-Age=60");

        assertThat(cookiesSentTo(manager, "http://bank.example/"))
                .containsExactly("session=abc");

        assertThat(cookiesSentTo(manager, "http://BANK.example/"))
                .containsExactly("session=abc");

        assertThat(cookiesSentTo(manager, "http://www.bank.example/"))
                .isEmpty();
    }

    @Test
    void replacementUpdatesHostOnlyScope() throws Exception {
        setCookies(manager, "http://bank.example/", "session=host");
        setCookies(manager, "http://bank.example/", "session=domain; Domain=bank.example");

        assertThat(cookiesSentTo(manager, "http://www.bank.example/")).containsExactly("session=domain");

        setCookies(manager, "http://bank.example/", "session=host-again");

        assertThat(cookiesSentTo(manager, "http://bank.example/")).containsExactly("session=host-again");
        assertThat(cookiesSentTo(manager, "http://www.bank.example/")).isEmpty();
    }

    @Test
    void cookieNamesAreCaseSensitive() throws Exception {
        setCookies(manager, "https://bank.example/", "SID=upper; Path=/");
        setCookies(manager, "https://bank.example/", "sid=lower; Path=/");

        assertThat(cookiesSentTo(manager, "https://bank.example/"))
                .containsExactlyInAnyOrder("SID=upper", "sid=lower");
    }

    @Test
    void differentlyCasedPersistentCookiesHaveNoVersionMetadata() throws Exception {
        setCookies(manager, "https://bank.example/", "SID=upper; Path=/; Max-Age=60");
        setCookies(manager, "https://bank.example/", "sid=lower; Path=/; Max-Age=60");

        assertThat(cookiesSentTo(manager, "https://bank.example/"))
                .containsExactlyInAnyOrder("SID=upper", "sid=lower");
    }

    @Test
    void sessionAndPersistentCookiesHaveNoVersionMetadata() throws Exception {
        setCookies(manager, "https://bank.example/", "SID=upper; Path=/");
        setCookies(manager, "https://bank.example/", "sid=lower; Path=/; Max-Age=60");

        assertThat(cookiesSentTo(manager, "https://bank.example/"))
                .containsExactlyInAnyOrder("SID=upper", "sid=lower");
    }

    @Test
    void leadingDotDoesNotChangeCookieIdentity() throws Exception {
        setCookies(manager, "https://bank.example/", "session=first; Domain=bank.example; Path=/");
        setCookies(manager, "https://bank.example/", "session=second; Domain=.bank.example; Path=/");

        assertThat(cookiesSentTo(manager, "https://bank.example/")).containsExactly("session=second");
    }

    @Test
    void dottedDomainDeletesCookieStoredWithoutLeadingDot() throws Exception {
        setCookies(manager, "https://bank.example/", "session=abc; Domain=bank.example; Path=/");
        assertThat(cookiesSentTo(manager, "https://bank.example/")).containsExactly("session=abc");

        setCookies(manager, "https://bank.example/", "session=; Domain=.bank.example; Path=/; Max-Age=0");

        assertThat(manager.getCookieStore().getCookies()).isEmpty();
    }

    @Test
    void domainWithoutLeadingDotDeletesCookieStoredWithLeadingDot() throws Exception {
        setCookies(manager, "https://bank.example/", "session=abc; Domain=.bank.example; Path=/");
        assertThat(cookiesSentTo(manager, "https://bank.example/")).containsExactly("session=abc");

        setCookies(manager, "https://bank.example/", "session=; Domain=bank.example; Path=/; Max-Age=0");

        assertThat(manager.getCookieStore().getCookies()).isEmpty();
    }

    @Test
    void removingACookiePreservesDifferentlyCasedNames() throws Exception {
        setCookies(manager, "https://bank.example/", "SID=upper; Domain=bank.example; Path=/");
        setCookies(manager, "https://bank.example/", "sid=lower; Domain=bank.example; Path=/");
        var cookie = new HttpCookie("SID", "");
        cookie.setDomain(".bank.example");
        cookie.setPath("/");

        assertThat(manager.getCookieStore().remove(URI.create("https://bank.example/"), cookie)).isTrue();
        assertThat(cookie.getDomain()).isEqualTo(".bank.example");
        assertThat(cookiesSentTo(manager, "https://bank.example/")).containsExactly("sid=lower");
    }

    @Test
    void secureCookieDoesNotBlockDifferentlyCasedName() throws Exception {
        setCookies(manager, "https://bank.example/", "SID=secure; Secure");
        setCookies(manager, "http://bank.example/", "sid=insecure");

        assertThat(cookiesSentTo(manager, "https://bank.example/"))
                .containsExactlyInAnyOrder("SID=secure", "sid=insecure");
    }

    @Test
    void storeReportsUniqueUrisAndClearsAllCookieNames() throws Exception {
        setCookies(manager, "https://bank.example/", "SID=upper");
        setCookies(manager, "https://bank.example/", "sid=lower");
        var store = manager.getCookieStore();

        assertThat(store.getURIs()).hasSize(1);
        assertThat(store.removeAll()).isTrue();
        assertThat(store.getCookies()).isEmpty();
        assertThat(store.getURIs()).isEmpty();
        assertThat(store.removeAll()).isFalse();
    }

    @Test
    void rejectedCookiesDoNotChangeTheScopeOfOtherCookies() throws Exception {
        var calls = new AtomicInteger();
        manager.setCookiePolicy((uri, cookie) -> calls.incrementAndGet() > 1);
        manager.put(URI.create("http://bank.example/"), Map.of("Set-Cookie", List.of(
                "session=abc", "session=abc; Domain=bank.example")));

        assertThat(cookiesSentTo(manager, "http://www.bank.example/")).containsExactly("session=abc");
    }

    @Test
    void distinguishesMultipleCookiesInTheSameResponse() throws Exception {
        manager.put(URI.create("http://bank.example/"), Map.of("Set-Cookie", List.of(
                "private=one", "shared=two; Domain=bank.example")));

        assertThat(cookiesSentTo(manager, "http://bank.example/")).containsExactlyInAnyOrder("private=one", "shared=two");
        assertThat(cookiesSentTo(manager, "http://www.bank.example/")).containsExactly("shared=two");
    }

    @Test
    void passesOriginalDomainToAnyCookieStore() throws Exception {
        CookieStore store = mock(CookieStore.class);
        manager = new BrowserLikeCookieManager(store, CookiePolicy.ACCEPT_ALL);
        URI uri = URI.create("http://bank.example/account/page");
        manager.put(uri, Map.of("Set-Cookie", List.of("private=one", "shared=two; Domain=bank.example")));

        var cookies = ArgumentCaptor.forClass(HttpCookie.class);
        verify(store, times(2)).add(eq(uri), cookies.capture());
        assertThat(cookies.getAllValues()).extracting(HttpCookie::getDomain).containsExactly(null, "bank.example");
        assertThat(cookies.getAllValues()).extracting(HttpCookie::getPath).containsExactly("/account", "/account");
    }

    @Test
    void originalServerPolicyStillAcceptsHostOnlyCookies() throws Exception {
        manager = new BrowserLikeCookieManager(new BrowserLikeCookieStore(), CookiePolicy.ACCEPT_ORIGINAL_SERVER);
        setCookies(manager, "http://bank.example/", "session=abc");

        assertThat(cookiesSentTo(manager, "http://bank.example/")).containsExactly("session=abc");
        assertThat(cookiesSentTo(manager, "http://www.bank.example/")).isEmpty();
    }

    @Test
    void customPoliciesStillReceiveTheDefaultDomain() throws Exception {
        var domain = new AtomicReference<String>();
        manager.setCookiePolicy((uri, cookie) -> {
            domain.set(cookie.getDomain());
            return true;
        });
        setCookies(manager, "https://bank.example/", "session=abc");

        assertThat(domain).hasValue("bank.example");
        assertThat(cookiesSentTo(manager, "https://bank.example/")).containsExactly("session=abc");
        assertThat(cookiesSentTo(manager, "https://www.bank.example/")).isEmpty();
    }

    @Test
    void hostOnlyCookiesFromDifferentHostsDoNotReplaceEachOther() throws Exception {
        setCookies(manager, "http://bank.example/", "session=bank");
        setCookies(manager, "http://shop.example/", "session=shop");

        assertThat(cookiesSentTo(manager, "http://bank.example/")).containsExactly("session=bank");
        assertThat(cookiesSentTo(manager, "http://shop.example/")).containsExactly("session=shop");
    }

    @Test
    void storesCookiesOnlyForMatchingPorts() throws Exception {
        var store = mock(CookieStore.class);
        var uri = URI.create("http://bank.example/");

        manager = new BrowserLikeCookieManager(store, CookiePolicy.ACCEPT_ALL);

        manager.put(uri, Map.of("Set-Cookie2", List.of(
                "allowed=1; Version=1; Port=\"80,8080\"",
                "blocked=1; Version=1; Port=\"443\"",
                "default=1; Version=1; Port")));

        var cookies = ArgumentCaptor.forClass(HttpCookie.class);
        verify(store, times(2)).add(eq(uri), cookies.capture());
        assertThat(cookies.getAllValues()).extracting(HttpCookie::getName).containsExactly("allowed", "default");
        assertThat(cookies.getAllValues().get(1).getPortlist()).isEqualTo("80");
    }
}

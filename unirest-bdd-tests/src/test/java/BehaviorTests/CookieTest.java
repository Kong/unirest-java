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

import kong.unirest.cookies.BrowserLikeCookieManager;
import kong.unirest.core.*;

import org.junit.jupiter.api.Test;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.time.Month;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;

import static java.time.LocalDateTime.of;
import static org.junit.jupiter.api.Assertions.*;

class CookieTest extends BddTest {

    @Test
    void canSetCookie(){
        Unirest.get(MockServer.GET)
                .cookie("flavor","snickerdoodle")
                .cookie("size", "large")
                .asObject(RequestCapture.class)
                .getBody()
                .assertCookie("flavor", "snickerdoodle")
                .assertCookie("size", "large");
    }

    @Test
    void cookieValueCannotAddOtherCookies(){
        var request = Unirest.get(MockServer.GET).cookie("lang", "en");

        assertThrows(IllegalArgumentException.class, () -> request.cookie("lang", "en; session=attacker"));
        assertThrows(IllegalArgumentException.class, () -> request.cookie(new Cookie("session=attacker; lang", "en")));

        request.asObject(RequestCapture.class)
                .getBody()
                .assertCookie("lang", "en")
                .assertNoCookie("session");
    }

    @Test
    void canSetAsCookie(){
        Unirest.get(MockServer.GET)
                .cookie(new Cookie("flavor", "snickerdoodle"))
                .cookie(new Cookie("size", "large"))
                .asObject(RequestCapture.class)
                .getBody()
                .assertCookie("flavor", "snickerdoodle")
                .assertCookie("size", "large");
    }

    @Test
    void canSetAsCookieCollection(){
        Unirest.get(MockServer.GET)
                .cookie(Arrays.asList(
                        new Cookie("flavor", "snickerdoodle"),
                        new Cookie("size", "large"))
                )
                .asObject(RequestCapture.class)
                .getBody()
                .assertCookie("flavor", "snickerdoodle")
                .assertCookie("size", "large");
    }


    @Test
    void willManageCookiesByDefault() {
        MockServer.expectCookie("JSESSIONID", "ABC123");
        Unirest.get(MockServer.GET).asEmpty();
        Unirest.get(MockServer.GET)
                .asObject(RequestCapture.class)
                .getBody()
                .assertCookie("JSESSIONID", "ABC123");
    }

    @Test
    void shuttingDownWithClearedOptionsDropsStoredCookies() {
        MockServer.expectCookie("Pequod", "Ishmael");
        Unirest.get(MockServer.GET).asEmpty();

        Unirest.shutDown(true);
        MockServer.clearCookies();

        parse(Unirest.get(MockServer.GET).asJson())
                .assertNoCookie("Pequod");
    }

    @Test
    void managesCookieNamesCaseSensitively() {
        MockServer.expectCookie("SID", "upper");
        MockServer.expectCookie("sid", "lower");
        Unirest.get(MockServer.GET).asEmpty();

        MockServer.clearCookies();
        Unirest.get(MockServer.GET)
                .asObject(RequestCapture.class)
                .getBody()
                .assertCookie("SID", "upper")
                .assertCookie("sid", "lower");
    }

    @Test
    void managesPersistentCookieNamesCaseSensitively() {
        MockServer.addResponseHeader("Set-Cookie", "SID=upper; Path=/; Max-Age=60");
        MockServer.addResponseHeader("Set-Cookie", "sid=lower; Path=/; Max-Age=60");
        Unirest.get(MockServer.GET).asEmpty();

        MockServer.clearHeaders();
        Unirest.get(MockServer.GET)
                .asObject(RequestCapture.class)
                .getBody()
                .assertHeaderSize("Cookie", 1)
                .assertHeader("Cookie", header -> header.assertRawValue("SID=upper; sid=lower"))
                .assertCookie("SID", "upper")
                .assertCookie("sid", "lower");
    }

    @Test
    void sendsPersistentCookieWithoutLegacyMetadataOverHttp() {
        MockServer.addResponseHeader("Set-Cookie", "s=1; Max-Age=60; Path=/");
        Unirest.get(MockServer.GET).asEmpty();

        MockServer.clearHeaders();
        Unirest.get(MockServer.GET)
                .asObject(RequestCapture.class)
                .getBody()
                .assertHeaderSize("Cookie", 1)
                .assertHeader("Cookie", header -> header.assertRawValue("s=1"));
    }

    @Test
    void keepsCommasInPersistentCookieValuesOverHttp() {
        MockServer.addResponseHeader("Set-Cookie", "crew=Ahab,Starbuck; Max-Age=60; Path=/");
        Unirest.get(MockServer.GET).asEmpty();

        MockServer.clearHeaders();
        Unirest.get(MockServer.GET)
                .asObject(RequestCapture.class)
                .getBody()
                .assertHeader("Cookie", header -> header.assertRawValue("crew=Ahab,Starbuck"));
    }

    @Test
    void maxAgeOverridesExpiresAndDeletesCookiesOverHttp() {
        MockServer.addResponseHeader("Set-Cookie",
                "session=abc; Expires=Wed, 09 Jun 2021 10:18:14 GMT; Max-Age=3600; Path=/");
        Unirest.get(MockServer.GET).asEmpty();

        MockServer.clearHeaders();
        Unirest.get(MockServer.GET).asObject(RequestCapture.class).getBody().assertCookie("session", "abc");

        MockServer.addResponseHeader("Set-Cookie", "session=expired; Max-Age=-1; Path=/");
        Unirest.get(MockServer.GET).asEmpty();

        MockServer.clearHeaders();
        Unirest.get(MockServer.GET).asObject(RequestCapture.class).getBody().assertNoCookie("session");
    }

    @Test
    void cookiePathRequiresASlashBoundaryOverHttp() {
        MockServer.addResponseHeader("Set-Cookie", "session=abc; Path=/get/foo");
        Unirest.get(MockServer.GET + "/foo/passed").asEmpty();

        MockServer.clearHeaders();
        Unirest.get(MockServer.GET + "/foo/passed")
                .asObject(RequestCapture.class)
                .getBody()
                .assertCookie("session", "abc");
        Unirest.get(MockServer.GET + "/foobar/passed")
                .asObject(RequestCapture.class)
                .getBody()
                .assertNoCookie("session");
    }

    @Test
    void defaultCookiePathIncludesTheParentOverHttp() {
        MockServer.addResponseHeader("Set-Cookie", "session=abc");
        Unirest.get(MockServer.GET + "/foo/passed").asEmpty();

        MockServer.clearHeaders();
        Unirest.get(MockServer.GET + "/foo").asEmpty();
        MockServer.lastRequest().assertCookie("session", "abc");
    }

    @Test
    void rejectsInvalidSecurePrefixCookies() {
        MockServer.expectCookie("__Secure-id", "abc");
        MockServer.expectCookie("ordinary", "ok");
        Unirest.get(MockServer.GET).asEmpty();

        MockServer.clearCookies();
        Unirest.get(MockServer.GET)
                .asObject(RequestCapture.class)
                .getBody()
                .assertNoCookie("__Secure-id")
                .assertCookie("ordinary", "ok");
    }

    @Test
    void canGetCookiesFromTheResponse() {
        MockServer.expectCookie("JSESSIONID", "ABC123");
        MockServer.expectCookie("color", "ruby");

        var response = Unirest.get(MockServer.GET).asEmpty();

        assertEquals("ABC123", response.getCookies().getNamed("JSESSIONID").getValue());
        assertEquals("ruby", response.getCookies().getNamed("color").getValue());
    }

    @Test
    void getNamedDoesNotReturnACookieWhoseNameOnlyDiffersInCase() {
        MockServer.addResponseHeader("Set-Cookie", "SESSION=attacker; Path=/");
        MockServer.addResponseHeader("Set-Cookie", "session=real; Path=/; Secure; HttpOnly");

        var cookies = Unirest.get(MockServer.GET).asEmpty().getCookies();

        assertEquals("real", cookies.getNamed("session").getValue());
        assertTrue(cookies.getNamed("session").isHttpOnly());
        assertEquals("attacker", cookies.getNamed("SESSION").getValue());
        assertFalse(cookies.getNamed("SESSION").isHttpOnly());
    }

    @Test
    void canGetCookiesWhenAnAttributeHasNoValue() {
        MockServer.addResponseHeader("Set-Cookie", "captain=Ahab; Expires; Path=/");
        MockServer.addResponseHeader("Set-Cookie", "mate=Starbuck; Max-Age; Path=/");

        var cookies = Unirest.get(MockServer.GET).asEmpty().getCookies();

        assertEquals("Ahab", cookies.getNamed("captain").getValue());
        assertNull(cookies.getNamed("captain").getExpiration());
        assertEquals("Starbuck", cookies.getNamed("mate").getValue());
        assertNull(cookies.getNamed("mate").getMaxAge());
    }

    @Test
    void canGetUnicode() {
        MockServer.expectCookie("nepali", "फनकी");

        var response = Unirest.get(MockServer.GET).asEmpty();

        assertEquals("फनकी", response.getCookies().getNamed("nepali").getUrlDecodedValue());
    }

    @Test
    void canGetValuesWithBadCharacters() {
        MockServer.expectCookie("odd", "1=2;3=4");

        var response = Unirest.get(MockServer.GET).asEmpty();

        assertEquals("1=2;3=4", response.getCookies().getNamed("odd").getUrlDecodedValue());
    }

    @Test
    void complicatedCookies(){
        expectCoookie(42);

        var response = Unirest.get(MockServer.GET).asEmpty();

        Cookie back = response.getCookies().getNamed("color");
        assertEquals("blue", back.getValue());
        assertEquals("localhost", back.getDomain());
        assertEquals("/get", back.getPath());
        assertTrue(back.isHttpOnly());
        assertFalse(back.isSecure());
        assertEquals(42, back.getMaxAge());
    }

    @Test
    void cookieLifeCycle() {
        // the default ACCEPT_ORIGINAL_SERVER rejects a Domain without a dot, such as localhost
        // Unirest.config().enableCookieManagement(new DomainMatchCookiePolicy());
        expectCoookie(42);
        var r1 = Unirest.get(MockServer.GET).asObject(RequestCapture.class);
        assertNotNull(r1.getCookies().getNamed("color"));

        MockServer.clearCookies();
        expectCoookie(0);

        var r2 = Unirest.get(MockServer.GET).asObject(RequestCapture.class);
        assertNotNull(r1.getCookies().getNamed("color"));
        r2.getBody().assertCookie("color", "blue");

        MockServer.clearCookies();
        var r3 = Unirest.get(MockServer.GET).asObject(RequestCapture.class);
        r3.getBody().assertNoCookie("color");
    }

    private void expectCoookie(int expiry) {
       var cookie = new io.javalin.http.Cookie("color", "blue");
        cookie.setDomain("localhost");
        cookie.setPath("/get");
        cookie.setHttpOnly(true);
        cookie.setSecure(false);
        cookie.setMaxAge(expiry);
        MockServer.expectCookie(cookie);
    }

    @Test
    void canTurnOffCookieManagement() {
        Unirest.config().cookieHandling(null);
        MockServer.expectCookie("JSESSIONID", "ABC123");
        Unirest.get(MockServer.GET).asEmpty();
        Unirest.get(MockServer.GET)
                .asObject(RequestCapture.class)
                .getBody()
                .assertNoCookie("JSESSIONID");
    }

    @Test
    void acceptsCookiesForAnyDomain() {
        expectCookieForAnotherHost();
        Unirest.config().cookieHandling(new CookieManager(null, CookiePolicy.ACCEPT_ALL));
        Unirest.get(MockServer.GET).asEmpty();

        MockServer.clearCookies();
        Unirest.get(MockServer.ALTGET)
                .asObject(RequestCapture.class)
                .getBody()
                .assertCookie("color", "blue");
    }

    // MockServer accepts the absolute-form requests a client sends to an HTTP proxy, so it can answer for any host here
    @Test
    void cookiesAreNotSentToAHostThatOnlySharesASuffix() {
        Unirest.config().proxy("localhost", MockServer.PORT);
        MockServer.expectCookie("JSESSIONID", "ABC123");
        Unirest.get("http://bank.example/get").asEmpty();

        MockServer.clearCookies();
        Unirest.get("http://notbank.example/get")
                .asObject(RequestCapture.class)
                .getBody()
                .assertNoCookie("JSESSIONID");
    }

    @Test
    void cookiesAreStillSentBackToTheirHost() {
        Unirest.config().proxy("localhost", MockServer.PORT);
        MockServer.expectCookie("JSESSIONID", "ABC123");
        Unirest.get("http://bank.example/get").asEmpty();

        MockServer.clearCookies();
        Unirest.get("http://bank.example/get")
                .asObject(RequestCapture.class)
                .getBody()
                .assertCookie("JSESSIONID", "ABC123");
    }

    @Test
    void hostOnlyCookiesAreNotSentToSubdomains() {
        Unirest.config().proxy("localhost", MockServer.PORT);
        MockServer.expectCookie("JSESSIONID", "ABC123");
        Unirest.get("http://bank.example/get").asEmpty();

        MockServer.clearCookies();
        Unirest.get("http://bank.example/get")
                .asObject(RequestCapture.class)
                .getBody()
                .assertCookie("JSESSIONID", "ABC123");
        Unirest.get("http://www.bank.example/get")
                .asObject(RequestCapture.class)
                .getBody()
                .assertNoCookie("JSESSIONID");
    }

    @Test
    void hostOnlyCookieFromPublicSuffixIsSentOnlyToThatHost() {
        Unirest.config().proxy("localhost", MockServer.PORT)
                .cookieHandling(new BrowserLikeCookieManager("co.uk"::equals));
        MockServer.expectCookie("session", "abc");
        Unirest.get("http://co.uk/get").asEmpty();

        MockServer.clearCookies();
        Unirest.get("http://co.uk/get")
                .asObject(RequestCapture.class)
                .getBody()
                .assertCookie("session", "abc");
        Unirest.get("http://bank.co.uk/get")
                .asObject(RequestCapture.class)
                .getBody()
                .assertNoCookie("session");
    }

    @Test
    void domainMatchPolicyRejectsCookiesForAnotherHost() {
        expectCookieForAnotherHost();
        Unirest.get(MockServer.GET).asEmpty();

        MockServer.clearCookies();
        Unirest.get(MockServer.ALTGET)
                .asObject(RequestCapture.class)
                .getBody()
                .assertNoCookie("color");
    }

    @Test
    void cookiesAreNotStoredForADomainThatOnlySharesASuffix() {
        Unirest.config().proxy("localhost", MockServer.PORT);
        var cookie = new io.javalin.http.Cookie("session", "attacker");
        cookie.setDomain("bank.example");
        MockServer.expectCookie(cookie);
        Unirest.get("http://evilbank.example/get").asEmpty();

        MockServer.clearCookies();
        Unirest.get("http://bank.example/get")
                .asObject(RequestCapture.class)
                .getBody()
                .assertNoCookie("session");
    }

    @Test
    void domainMatchPolicyKeepsCookiesForTheRequestHost() {
        expectCoookie(42);
        MockServer.expectCookie("JSESSIONID", "ABC123");
        Unirest.get(MockServer.GET).asEmpty();

        MockServer.clearCookies();
        Unirest.get(MockServer.GET)
                .asObject(RequestCapture.class)
                .getBody()
                .assertCookie("color", "blue")
                .assertCookie("JSESSIONID", "ABC123");
    }

    @Test
    void canSetYourOwnCookieManager() {
        Unirest.config().cookieHandling(new CookieManager(null, CookiePolicy.ACCEPT_NONE));
        MockServer.expectCookie("JSESSIONID", "ABC123");
        Unirest.get(MockServer.GET).asEmpty();

        MockServer.clearCookies();
        Unirest.get(MockServer.GET)
                .asObject(RequestCapture.class)
                .getBody()
                .assertNoCookie("JSESSIONID");
    }

    private void expectCookieForAnotherHost() {
        var cookie = new io.javalin.http.Cookie("color", "blue");
        cookie.setDomain("127.0.0.1");
        cookie.setPath("/get");
        MockServer.expectCookie(cookie);
    }

    @Test
    void doubleQuotedValues() {
        MockServer.expectCookie(new io.javalin.http.Cookie("foo", "\"bar\""));

        var res = Unirest.get(MockServer.GET)
                .cookie("baz", "\"  wut  \"")
                .asObject(RequestCapture.class);

        res.getBody().assertCookie("baz", "  wut  ");

        var cookie = res
                .getCookies()
                .getNamed("foo");

        assertEquals("bar", cookie.getValue());
    }

    @Test
    void canSetDefaultCookie() {
        Unirest.config().addDefaultCookie("flavor","snickerdoodle");

        Unirest.get(MockServer.GET)
                .cookie("size", "large")
                .asObject(RequestCapture.class)
                .getBody()
                .assertCookie("flavor", "snickerdoodle")
                .assertCookie("size", "large");
    }

    @Test
    void canSetDefaultCookieAsFullCookieObj() {
        Unirest.config().addDefaultCookie(new Cookie("flavor","snickerdoodle"));

        Unirest.get(MockServer.GET)
                .cookie("size", "large")
                .asObject(RequestCapture.class)
                .getBody()
                .assertCookie("flavor", "snickerdoodle")
                .assertCookie("size", "large");
    }

    @Test
    void stringCookieParsing() {
        // The server is going to return a cookie set to expire in 2140
        MockServer.addResponseHeader("Set-Cookie", getCookieValue(of(2140, Month.APRIL, 2, 4, 20, 0).atZone(ZoneId.of("UTC"))));

        // We make a request and the cookie is returned and we have the cookie
        // It should now be in our store
        var r1 = Unirest.get(MockServer.GET).asObject(RequestCapture.class);
        assertNotNull(r1.getCookies().getNamed("color"));

    }

    @Test
    void newAgeCookies() {
        Unirest.config().cookieSpec("standard");
        MockServer.addResponseHeader("Set-Cookie", "cookie_name=blah;Max-Age=86400;Expires=Wed, 9 Dec 2220 20:26:05 GMT;Path=/;Domain=localhost;HTTPOnly");

        var response = Unirest.get(MockServer.GET).asObject(RequestCapture.class);
        assertNotNull(response.getCookies().getNamed("cookie_name"));

        var r2 = Unirest.get(MockServer.GET).asObject(RequestCapture.class);
        r2.getBody().assertCookie("cookie_name","blah");
    }

    private String getCookieValue(ZonedDateTime dt) {
        var date = dt.format(DateTimeFormatter.ofPattern("EEE, dd-MMM-yyyy HH:mm:ss zzz"));
        return String.format("color=blue; Path=/get; Max-Age=6000; Domain=localhost; Expires=%s; HttpOnly", date);
    }
}

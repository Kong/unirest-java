# Cookies

Unirest can send cookies explicitly or manage them automatically. The behavior described
here applies to the default Java HTTP client.

The optional cookie management module has zero runtime dependencies and can be used
independently with Java's native HTTP client as well as with Unirest.

## Automatic cookie management

Automatic cookie management is **disabled by default**. To use Unirest's browser-like
cookie manager, add the cookie management module alongside `unirest-java-core`:

```xml
<dependency>
    <groupId>com.konghq</groupId>
    <artifactId>unirest-cookie-management</artifactId>
    <version>${unirest.version}</version>
    <scope>compile</scope>
</dependency>
```

Define the Maven property `unirest.version` to match your Unirest core dependency. The explicit
compile scope overrides the test scope currently specified for this module in the Unirest
BOM. The module is optional; you can also use a JDK or custom `CookieHandler` without it.

Configure a handler before making requests to store accepted cookies from response
`Set-Cookie` headers and send applicable cookies on later requests:

```java
import kong.unirest.cookies.BrowserLikeCookieManager;
import kong.unirest.core.Unirest;

Unirest.config().cookieHandling(new BrowserLikeCookieManager());

// If this response sets a cookie, a later matching request will send it.
Unirest.get("https://example.com/login").asEmpty();
Unirest.get("https://example.com/account").asString();
```

Each new `BrowserLikeCookieManager` stores cookies in memory; they are not persisted
across application restarts. Pass separate managers to separate instances for isolated
stores, or share a manager to share its store. Use `cookieHandling(null)` to disable
automatic storage and sending before the client starts; explicit request cookies and
response cookie inspection remain available. Once the client has started, reset it before
changing its handler.

When upgrading, replace `enableCookieManagement`, `cookiePolicy`, `cookieStore`, and
`cookieManager` configuration calls with `cookieHandling(...)`. Configure the desired
store and policy on the manager you pass in, as shown below.

## Explicit request cookies

Add cookies to an individual request, or configure a default cookie for all requests made
with an instance:

```java
import kong.unirest.core.Cookie;
import kong.unirest.core.Unirest;

Unirest.config().addDefaultCookie("language", "en");

Unirest.get("https://example.com/preferences")
        .cookie("theme", "dark")
        .cookie(new Cookie("view", "compact"))
        .asString();
```

These methods add `Cookie` request headers directly, sending only the cookie name and
value. They bypass the automatic store and cookie policy (including domain, path, and
expiration checks). Semicolons (`;`) are rejected in cookie names and values.

Because default cookies are sent on every request made with that configuration, avoid
using them for credentials when an instance can contact multiple hosts.

## Reading response cookies

`getCookies()` parses the current response's `Set-Cookie` headers regardless of whether
automatic management is enabled or the cookie was accepted into the store. `getNamed()`
returns `null` when the named cookie is absent:

```java
import kong.unirest.core.Cookie;
import kong.unirest.core.HttpResponse;
import kong.unirest.core.Unirest;

HttpResponse<String> response = Unirest.get("https://example.com/login").asString();
Cookie session = response.getCookies().getNamed("session");
if (session != null) {
    String value = session.getValue();
    String path = session.getPath();
    boolean secure = session.isSecure();
}
```

## Cookie policies

The configured handler controls cookie acceptance. For a `java.net.CookieManager`, supply
any `java.net.CookiePolicy`, such as `ACCEPT_NONE`, `ACCEPT_ORIGINAL_SERVER`,
`ACCEPT_ALL`, `BrowserLikeCookiePolicy`, or your own. For example, to use the JDK's
original-server policy with Unirest's browser-like store:

```java
import java.net.CookieManager;
import java.net.CookiePolicy;
import kong.unirest.cookies.BrowserLikeCookieStore;
import kong.unirest.core.Unirest;

Unirest.config()
        .cookieHandling(new CookieManager(new BrowserLikeCookieStore(),
                CookiePolicy.ACCEPT_ORIGINAL_SERVER));
```

`ACCEPT_ALL` allows one host to set a cookie for another. `BrowserLikeCookieManager` uses
`BrowserLikeCookiePolicy`, which accepts cookies without a `Domain` attribute, or when the
`Domain` matches the request host or an eligible parent
domain. Matching is case-insensitive, ignores a leading dot, and does not allow partial-label
matches (for example, `api.example.com` can set a cookie for `example.com`, but not for
`other.example.com`). It does **not** consult a public suffix list, so a host such as
`shop.co.uk` can set a cookie for `co.uk` unless a public-suffix matcher is provided. See
[Public suffixes with Guava](#public-suffixes-with-guava) below.

To add a custom check, combine it with the browser-like policy and pass both the policy
and store to a `CookieManager`:

```java
import java.net.CookieManager;
import kong.unirest.cookies.BrowserLikeCookiePolicy;
import kong.unirest.cookies.BrowserLikeCookieStore;
import kong.unirest.core.Unirest;

BrowserLikeCookiePolicy domainPolicy = new BrowserLikeCookiePolicy();
Unirest.config()
        .cookieHandling(new CookieManager(new BrowserLikeCookieStore(), (uri, cookie) ->
                domainPolicy.shouldAccept(uri, cookie)
                        && !cookie.getName().equals("tracking")));
```

## Public suffixes with Guava

Unirest does not require Guava at runtime. To use its public suffix data, add Guava to
your application (choose a maintained version appropriate for your project):

```xml
<dependency>
    <groupId>com.google.guava</groupId>
    <artifactId>guava</artifactId>
    <version>33.8.0-jre</version>
</dependency>
```

Pass a `PublicDomainMatcher` to `BrowserLikeCookiePolicy`. The matcher receives a
lowercased domain with no leading dot and returns `true` if that domain should be rejected.
This example also rejects malformed domains before calling
`InternetDomainName.from`:

```java
import com.google.common.net.InternetDomainName;
import java.net.CookieManager;
import kong.unirest.cookies.BrowserLikeCookiePolicy;
import kong.unirest.cookies.BrowserLikeCookieStore;
import kong.unirest.core.Unirest;

BrowserLikeCookiePolicy.PublicDomainMatcher publicSuffixMatcher = domain ->
        !InternetDomainName.isValid(domain)
                || InternetDomainName.from(domain).isPublicSuffix();

Unirest.config()
        .cookieHandling(new CookieManager(new BrowserLikeCookieStore(),
                new BrowserLikeCookiePolicy(publicSuffixMatcher)));
```

With this configuration, `Domain=co.uk` from `shop.co.uk` is rejected, preventing that
cookie from being shared with `bank.co.uk`. Keep Guava up to date to receive public
suffix updates (`isPublicSuffix()` uses Guava's public suffix data, including private
suffixes).

The matcher is also consulted for exact-host domains, including domains supplied by the
JDK cookie manager when a cookie omits the `Domain` attribute.

## Custom stores

`BrowserLikeCookieManager` uses an in-memory `BrowserLikeCookieStore`, which prevents
partial-label domain matches (such as `example.com` matching `notexample.com`), rejects
`Secure` cookies received over HTTP, and prevents HTTP responses from replacing
overlapping `Secure` cookies.

To use a custom `java.net.CookieStore` (for example, a persistent store), supply it and
the desired policy to a `CookieManager` before the client starts:

```java
import java.net.CookieManager;
import java.net.CookieStore;
import kong.unirest.cookies.BrowserLikeCookiePolicy;
import kong.unirest.core.Unirest;

// Replace with your own CookieStore implementation if persistence is needed.
CookieStore store = new CookieManager().getCookieStore();
Unirest.config()
        .cookieHandling(new CookieManager(store, new BrowserLikeCookiePolicy()));

// Clear cookies from this store when they are no longer needed.
store.removeAll();
```

Using a different store—or passing `null` to the `CookieManager` constructor, which selects
the JDK's in-memory store—removes `BrowserLikeCookieStore`'s protections. A custom store is
responsible for its own persistence and equivalent security checks.

## Custom cookie managers

To take over cookie handling completely, supply any `java.net.CookieHandler`. For example,
the JDK's default `CookieManager` uses its own in-memory store and original-server policy:

```java
import java.net.CookieManager;
import kong.unirest.core.Unirest;

Unirest.config()
        .cookieHandling(new CookieManager());
```

A custom handler is responsible for its own security checks; the browser-like store and
policy protections do not apply unless the handler uses them.

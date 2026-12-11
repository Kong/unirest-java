# Cookies

Unirest can send cookies explicitly or manage them automatically. The behavior described
here applies to the default Java HTTP client.

## Automatic cookie management

Automatic cookie management is **disabled by default**. Enable it to store accepted
cookies from response `Set-Cookie` headers and send applicable cookies on later requests:

```java
import kong.unirest.core.Unirest;

Unirest.config().enableCookieManagement(true);

// If this response sets a cookie, a later matching request will send it.
Unirest.get("https://example.com/login").asEmpty();
Unirest.get("https://example.com/account").asString();
```

By default, cookies are stored in memory per `UnirestInstance` and are not persisted
across application restarts. Use `enableCookieManagement(false)` to disable automatic
storage and sending; explicit request cookies and response cookie inspection remain
available.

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

When automatic cookie management is enabled, Unirest uses a `java.net.CookieManager` with
the JDK's `CookiePolicy.ACCEPT_ORIGINAL_SERVER`. That is the strictest of the JDK policies:
it only accepts a cookie whose `Domain` matches the host the request went to, and a `Domain`
such as `bank.example` from a response from `www.bank.example` is rejected. Cookies set with
no `Domain` attribute are accepted.

You can provide any `java.net.CookiePolicy` (`ACCEPT_NONE`, `ACCEPT_ALL`, Unirest's
`DomainMatchCookiePolicy`, or your own); note that `ACCEPT_ALL` allows one host to set a
cookie for another:

```java
import java.net.CookiePolicy;
import kong.unirest.core.Unirest;

Unirest.config()
        .enableCookieManagement(true)
        .cookiePolicy(CookiePolicy.ACCEPT_ALL);
```

`DomainMatchCookiePolicy` is the looser RFC 6265 domain match: it accepts cookies without a
`Domain` attribute, or when the `Domain` matches the request host or an eligible parent
domain. Matching is case-insensitive, ignores a leading dot, and does not allow partial-label
matches (for example, `api.example.com` can set a cookie for `example.com`, but not for
`other.example.com`). It does **not** consult a public suffix list, so a host such as
`shop.co.uk` can set a cookie for `co.uk` unless a public-suffix matcher is provided. See
[Public suffixes with Guava](#public-suffixes-with-guava) below.

```java
import kong.unirest.core.DomainMatchCookiePolicy;
import kong.unirest.core.Unirest;

Unirest.config()
        .enableCookieManagement(true)
        .cookiePolicy(new DomainMatchCookiePolicy());
```

A custom policy replaces the configured one, so combine it with another policy if you want
both checks:

```java
import kong.unirest.core.DomainMatchCookiePolicy;
import kong.unirest.core.Unirest;

DomainMatchCookiePolicy domainPolicy = new DomainMatchCookiePolicy();
Unirest.config()
        .enableCookieManagement(true)
        .cookiePolicy((uri, cookie) ->
                domainPolicy.shouldAccept(uri, cookie)
                        && !cookie.getName().equals("tracking"));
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

Pass a `PublicDomainMatcher` to `DomainMatchCookiePolicy`. The matcher receives a
lowercased domain with no leading dot and returns `true` if that domain should be rejected
as a parent cookie domain. This example also rejects malformed domains before calling
`InternetDomainName.from`:

```java
import com.google.common.net.InternetDomainName;
import kong.unirest.core.DomainMatchCookiePolicy;
import kong.unirest.core.Unirest;

DomainMatchCookiePolicy.PublicDomainMatcher publicSuffixMatcher = domain ->
        !InternetDomainName.isValid(domain)
                || InternetDomainName.from(domain).isPublicSuffix();

Unirest.config()
        .enableCookieManagement(true)
        .cookiePolicy(new DomainMatchCookiePolicy(publicSuffixMatcher));
```

With this configuration, `Domain=co.uk` from `shop.co.uk` is rejected, preventing that
cookie from being shared with `bank.co.uk`. Keep Guava up to date to receive public
suffix updates (`isPublicSuffix()` uses Guava's public suffix data, including private
suffixes).

Note that `PublicDomainMatcher` is only consulted for candidate parent domains—exact host
matches are accepted before it runs, and non-matching dotless domains are rejected without
calling it.

## Custom stores

By default, Unirest uses an in-memory `DomainBoundaryCookieStore`, which prevents
partial-label domain matches (such as `example.com` matching `notexample.com`), rejects
`Secure` cookies received over HTTP, and prevents HTTP responses from replacing
overlapping `Secure` cookies.

To use a custom `java.net.CookieStore` (for example, a persistent store), configure it
before the client starts. The configured policy still controls acceptance:

```java
import java.net.CookieManager;
import java.net.CookieStore;
import kong.unirest.core.Unirest;

// Replace with your own CookieStore implementation if persistence is needed.
CookieStore store = new CookieManager().getCookieStore();
Unirest.config()
        .enableCookieManagement(true)
        .cookieStore(store);

// Clear cookies from this store when they are no longer needed.
store.removeAll();
```

Replacing the default store—or passing `null` to `cookieStore(null)`, which selects the
JDK's in-memory store—removes `DomainBoundaryCookieStore`'s protections. A custom store
is responsible for its own persistence and equivalent security checks.

## Custom cookie managers

Unirest builds a `java.net.CookieManager` over the configured store and policy. To take over
cookie handling completely, for example with a manager that implements a newer cookie spec,
set your own:

```java
import java.net.CookieManager;
import java.net.CookiePolicy;
import kong.unirest.core.Unirest;

Unirest.config()
        .enableCookieManagement(true)
        .cookieManager(new CookieManager(myStore, CookiePolicy.ACCEPT_ORIGINAL_SERVER));
```

A manager owns its own store and policy, so configuring both a manager and a `cookieStore`
or `cookiePolicy` throws `UnirestConfigException`. A custom manager is responsible for its
own security checks; none of the defaults described above apply to it.

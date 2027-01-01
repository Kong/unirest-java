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

package kong.unirest.modules.gson;

import com.google.common.base.Charsets;
import com.google.common.io.Resources;
import kong.unirest.core.json.JSONObject;
import kong.unirest.core.json.JSONPointer;
import kong.unirest.core.json.JSONPointerException;
import org.junit.jupiter.api.Test;

import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;

class JSONPointerTest {
    // https://tools.ietf.org/html/rfc6901
    private static final String RFC_TEST = getResource("JSON_POINTER_REF.json");
    private final JSONObject obj = new JSONObject(RFC_TEST);

    public static String getResource(String resourceName){
        try {
            return Resources.toString(Resources.getResource(resourceName), Charsets.UTF_8);
        }catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void nullQuery() {
        var ex = assertThrows(NullPointerException.class, () -> obj.query((String)null));
        assertEquals("pointer cannot be null", ex.getMessage());
    }

    @Test
    void invalidPathQuery() {
        var ex = assertThrows(IllegalArgumentException.class, () -> obj.query("foo"));
        assertEquals("a JSON pointer should start with '/' or '#/'", ex.getMessage());
    }

    @Test
    void invalidPathQuery_downpath() {
        var ex = assertThrows(JSONPointerException.class, () -> obj.query("/shwoop/dedoop"));
        assertEquals("Path Segment Missing: shwoop", ex.getMessage());
    }

    @Test
    void arrayPartThatDoesNotExist() {
        var ex = assertThrows(JSONPointerException.class, () -> obj.query("/foo/5"));
        assertEquals("index 5 is out of bounds - the array has 2 elements", ex.getMessage());
    }

    @Test
    void referenceAnArrayAsAThing() {
        var ex = assertThrows(JSONPointerException.class, () -> obj.query("/foo/bar"));
        assertEquals("bar is not an array index", ex.getMessage());
    }

    @Test
    @SuppressWarnings("RedundantCast")
    void constructorMayNotTakeNull() {
        var ex = assertThrows(NullPointerException.class, () -> new JSONPointer((String) null));
        assertEquals("pointer cannot be null", ex.getMessage());
    }

    @Test
    void toStringReturnsOriginalString() {
        assertEquals("/foo/g~0h/baz", new JSONPointer("/foo/g~h/baz").toString());
        assertEquals("/foo/g~0h/baz", JSONPointer.compile("/foo/g~h/baz").toString());
    }

    @Test
    void canGetAsURIFragmanet() {
        assertEquals("#/foo/g%7Eh/baz", new JSONPointer("/foo/g~h/baz").toURIFragment());
    }

    @Test
    void compiledRootPointerConvertsToEmptyStringAndHash() {
        var compiled = JSONPointer.compile("#");
        assertThat(compiled.toString()).isEqualTo("");
        assertThat(compiled.toURIFragment()).isEqualTo("#");
    }

    @Test
    void constructedRootPointerConvertsToEmptyStringAndHash() {
        var constructed = new JSONPointer("#");
        assertThat(constructed.toString()).isEqualTo("");
        assertThat(constructed.toURIFragment()).isEqualTo("#");
        assertThat(constructed.queryFrom(obj)).isEqualTo(obj);
    }

    @Test
    void emptyPointerConvertsToEmptyStringAndHash() {
        var empty = new JSONPointer("");
        assertThat(empty.toString()).isEqualTo("");
        assertThat(empty.toURIFragment()).isEqualTo("#");
    }

    @Test
    void builtRootPointerConvertsToEmptyStringAndHash() {
        var built = JSONPointer.builder().build();
        assertThat(built.toString()).isEqualTo("");
        assertThat(built.toURIFragment()).isEqualTo("#");
    }

    @Test
    void emptyMemberNameStaysDistinctFromRoot() {
        var emptyMember = JSONPointer.compile("/");
        assertThat(emptyMember.toString()).isEqualTo("/");
        assertThat(emptyMember.toURIFragment()).isEqualTo("#/");
        assertThat(obj.query(emptyMember.toString())).isEqualTo(0);
        assertThat(obj.query(emptyMember.toURIFragment())).isEqualTo(0);
    }

    @Test
    void elementInObjectDoesNotExist() {
        assertNull(obj.query("/derpa"));
    }

    @Test
    void testRef_all() throws Exception {
        assertQueryJson(RFC_TEST, "");
    }

    @Test
    void testRef_Array() throws Exception {
        assertQueryJson("[\"bar\", \"baz\"]", "/foo");
    }

    @Test
    void testRef_ArrayZero() {
        assertEquals("bar", obj.query("/foo/0").toString());
    }

    @Test
    void testRef_Slash() {
        assertEquals(0, obj.query("/"));
    }

    @Test
    void testRef_ab() {
        assertEquals(1, obj.query("/a~1b"));
    }

    @Test
    void testRef_cd() {
        assertEquals(2, obj.query("/c%d"));
    }

    @Test
    void testRef_ef() {
        assertEquals(3, obj.query("/e^f"));
    }

    @Test
    void testRef_gh() {
        assertEquals(4, obj.query("/g|h"));
    }

    @Test
    void testRef_ij() {
        assertEquals(5, obj.query("/i\\j"));
    }

    @Test
    void testRef_kl() {
        assertEquals(6, obj.query("/k\"l"));
    }

    @Test
    void testRef_space() {
        assertEquals(7, obj.query("/ "));
    }

    @Test
    void testRef_mn() {
        assertEquals(8, obj.query("/m~0n"));
    }

    @Test
    void letsGoDeep() {
        assertEquals(true, obj.query("/cucu/0/banana/pants"));
    }

    @Test
    void builder(){
        var pointer = JSONPointer
                .builder()
                .append("foo")
                .append(4)
                .append("n~t")
                .append("bar/1")
                .build();

        assertEquals(new JSONPointer("/foo/4/n~0t/bar/1").toString(),
                pointer.toString());
    }

    @Test
    void uriFragmentQueries() throws Exception {
        assertQueryJson(RFC_TEST, "#");
        assertQueryJson("[\"bar\", \"baz\"]", "#/foo");
        assertEquals("bar", obj.query("#/foo/0").toString());
        assertEquals(0, obj.query("#/"));
        assertEquals(1, obj.query("#/a~1b"));
        assertEquals(2, obj.query("#/c%25d"));
        assertEquals(3, obj.query("#/e%5Ef"));
        assertEquals(4, obj.query("#/g%7Ch"));
        assertEquals(5, obj.query("#/i%5Cj"));
        assertEquals(6, obj.query("#/k%22l"));
        assertEquals(7, obj.query("#/%20"));
        assertEquals(8, obj.query("#/m~0n"));
    }

    @Test
    void uriFragmentRoundTrip() {
        var original = new JSONPointer("/foo/g~h/a~1b/baz");
        var roundTripped = new JSONPointer(original.toURIFragment());
        assertEquals(original.toString(), roundTripped.toString());
        assertEquals(1, obj.query(new JSONPointer("/a~1b").toURIFragment()));
        assertEquals(2, obj.query(new JSONPointer("/c%d").toURIFragment()));
        assertEquals(7, obj.query(new JSONPointer("/ ").toURIFragment()));
    }

    @Test
    void uriFragmentQueryKeepsLiteralPlus() {
        var whale = new JSONObject("{\"moby+dick\":\"whale\",\"moby dick\":\"book\"}");
        assertEquals("whale", whale.query("#/moby+dick"));
    }

    @Test
    void uriFragmentEncodesSpaceAsPercent20() {
        assertEquals("#/moby%20dick", new JSONPointer("/moby dick").toURIFragment());
    }

    @Test
    void arrayIndexEqualToLengthOrNegativeThrowsOutOfBounds() {
        assertThatThrownBy(() -> obj.query("/foo/2"))
                .isInstanceOf(JSONPointerException.class)
                .hasMessage("index 2 is out of bounds - the array has 2 elements");
        assertThatThrownBy(() -> obj.query("/foo/-1"))
                .isInstanceOf(JSONPointerException.class)
                .hasMessage("index -1 is out of bounds - the array has 2 elements");
    }

    private void assertQueryJson(String s, String s2) throws Exception {
        assertThatJson(obj.query(s2).toString())
                .isEqualTo(s);
    }

}

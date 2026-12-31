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
package kong.unirest.modules.jackson;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class JacksonEngineTest {
    JacksonEngine engine = new JacksonEngine();

    @Test
    void nullPrimitives() {
        assertThat(engine.newJsonPrimitive((Number)null).isJsonNull())
                .isTrue();
    }

    @Test
    void bigDecimal() {
        var bd = new BigDecimal("123456789012345678901234567890.67483");
        var prim = engine.newJsonPrimitive(bd);
        assertThat(prim.getAsBigDecimal())
                .isEqualTo(bd);
    }

    @Test
    void byteAndShortPrimitives() {
        assertThat(engine.newJsonPrimitive((Number) Byte.valueOf((byte) 12)).getAsInt()).isEqualTo(12);
        assertThat(engine.newJsonPrimitive((Number) Byte.valueOf((byte) -12)).getAsInt()).isEqualTo(-12);
        assertThat(engine.newJsonPrimitive((Number) Short.valueOf((short) 1234)).getAsInt()).isEqualTo(1234);
        assertThat(engine.newJsonPrimitive((Number) Short.valueOf((short) -1234)).getAsInt()).isEqualTo(-1234);
    }

    @Test
    void arrayInsertByteAndShort() {
        var array = engine.newEngineArray();
        array.put(0, (Number) Byte.valueOf((byte) 12));
        array.put(1, (Number) Byte.valueOf((byte) -12));
        array.put(2, (Number) Short.valueOf((short) 1234));
        array.put(3, (Number) Short.valueOf((short) -1234));

        assertThat(array.size()).isEqualTo(4);
        assertThat(array.get(0).getAsInt()).isEqualTo(12);
        assertThat(array.get(1).getAsInt()).isEqualTo(-12);
        assertThat(array.get(2).getAsInt()).isEqualTo(1234);
        assertThat(array.get(3).getAsInt()).isEqualTo(-1234);
    }

    @Test
    void arrayInsertNullNumber() {
        var array = engine.newEngineArray();
        array.put(0, (Number) null);

        assertThat(array.size()).isEqualTo(1);
        assertThat(array.get(0).isJsonNull()).isTrue();
    }
}
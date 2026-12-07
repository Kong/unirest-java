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

import kong.unirest.core.json.JSONObject;
import kong.unirest.core.json.JSONElement;

import java.util.Objects;

/**
 * Represents one operation in a JSON Patch document.
 *
 * <p>An item contains an operation, a target path, and an optional operation-specific value.
 * The value is the replacement or test value for {@link JsonPatchOperation#add},
 * {@link JsonPatchOperation#replace}, and {@link JsonPatchOperation#test}; for
 * {@link JsonPatchOperation#move} and {@link JsonPatchOperation#copy}, it is the source path.
 */
public class JsonPatchItem {
    private final JsonPatchOperation op;
    private final String path;
    private final Object value;

    /**
     * Creates a patch operation with an operation-specific value.
     *
     * @param op the operation to perform
     * @param path the target JSON Pointer path
     * @param value the value or source path required by the operation, if any
     */
    public JsonPatchItem(JsonPatchOperation op, String path, Object value){
        this.op = op;
        this.path = path;
        this.value = value;
    }

    /**
     * Creates a patch operation without an operation-specific value.
     *
     * @param op the operation to perform
     * @param path the target JSON Pointer path
     */
    public JsonPatchItem(JsonPatchOperation op, String path) {
        this(op, path, null);
    }

    /**
     * Creates a patch operation from its JSON representation.
     *
     * <p>The object must contain an {@code op} field naming a
     * {@link JsonPatchOperation} and a {@code path} field. If present, the operation-specific
     * field (either {@code value} or {@code from}) is read as the item's value.
     *
     * @param row the JSON object describing the operation
     */
    public JsonPatchItem(JSONObject row) {
        this.op = JsonPatchOperation.valueOf(row.getString("op"));
        this.path = row.getString("path");
        if(row.has(op.getOperationtype())) {
            this.value = row.get(op.getOperationtype());
        } else {
            this.value = null;
        }
    }

    /**
     * Compares this operation with another object for equality.
     *
     * @param o the object to compare
     * @return {@code true} if the object is a patch item with the same operation, path, and value
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) {return true;}
        if (o == null || getClass() != o.getClass()) {return false;}
        JsonPatchItem that = (JsonPatchItem) o;
        return op == that.op &&
                Objects.equals(path, that.path) &&
                Objects.equals(value, that.value);
    }

    /**
     * Returns a hash code based on this item's operation, path, and value.
     *
     * @return the hash code
     */
    @Override
    public int hashCode() {
        return Objects.hash(op, path, value);
    }

    /**
     * Returns this operation as a JSON object string.
     *
     * <p>The operation-specific field is included when the operation requires it or the value
     * is non-null.
     *
     * @return the JSON representation of this operation
     */
    @Override
    public String toString() {
        JSONObject json = new JSONObject()
                .put("op", op)
                .put("path", path);

        if(Objects.nonNull(value) || requiresValue()){
            json.put(op.getOperationtype(), value);
        }

        return json.toString();
    }

    /**
     * Serializes this operation as JSON, using the given mapper for values that are not
     * natively serializable by the JSON implementation.
     *
     * @param objectMapper the mapper used to serialize the operation value
     * @return the JSON representation of this operation
     */
    public String toString(ObjectMapper objectMapper) {
        if (isNaturallySerializable()) {
            return toString();
        }

        var operation = new JSONObject()
                .put("op", op)
                .put("path", path)
                .toString();

        return operation.substring(0, operation.length() - 1) +
                "," + JSONObject.quote(op.getOperationtype()) + ":" +
                objectMapper.writeValue(value) + "}";
    }

    private boolean isNaturallySerializable() {
        return     value == null
                || value instanceof String
                || value instanceof Number
                || value instanceof Boolean
                || value instanceof JSONElement;
    }

    private boolean requiresValue() {
        return op == JsonPatchOperation.add
                || op == JsonPatchOperation.replace
                || op == JsonPatchOperation.test;
    }

    /**
     * Returns the operation represented by this item.
     *
     * @return the JSON Patch operation
     */
    public JsonPatchOperation getOp() {
        return op;
    }

    /**
     * Returns the target JSON Pointer path for this operation.
     *
     * @return the target path
     */
    public String getPath() {
        return path;
    }

    /**
     * Returns the operation-specific value, or source path for a move or copy operation.
     *
     * @return the value or source path, or {@code null} if none was provided
     */
    public Object getValue() {
        return value;
    }
}
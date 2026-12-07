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

import kong.unirest.core.json.JSONArray;
import kong.unirest.core.json.JSONObject;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Builds a JSON Patch document from a sequence of operations.
 *
 * <p>Operations are added in the order they are called and serialized as a JSON array.
 */
public class JsonPatch {

    private List<JsonPatchItem> items = new ArrayList<>();

    /**
     * Creates an empty patch document.
     */
    public JsonPatch(){}

    /**
     * Creates a patch from its JSON array representation.
     *
     * <p>Each object in the array is read as a patch operation. Non-object elements are ignored.
     *
     * @param fromString the JSON array containing the patch operations
     */
    public JsonPatch(String fromString){
        for (Object row : new JSONArray(fromString)) {
            if(row instanceof JSONObject){
                items.add(new JsonPatchItem((JSONObject)row));
            }
        }
    }

    /**
     * Adds an operation that inserts a value at the specified path.
     *
     * @param path the target JSON Pointer path
     * @param value the value to add
     */
    public void add(String path, Object value) {
        items.add(new JsonPatchItem(JsonPatchOperation.add, path, value));
    }

    /**
     * Adds an operation that removes the value at the specified path.
     *
     * @param path the target JSON Pointer path
     */
    public void remove(String path) {
        items.add(new JsonPatchItem(JsonPatchOperation.remove, path));
    }

    /**
     * Adds an operation that replaces the value at the specified path.
     *
     * @param path the target JSON Pointer path
     * @param value the replacement value
     */
    public void replace(String path, Object value) {
        items.add(new JsonPatchItem(JsonPatchOperation.replace, path, value));
    }

    /**
     * Adds an operation that tests whether the value at the specified path matches the given value.
     *
     * @param path the target JSON Pointer path
     * @param value the value to compare against
     */
    public void test(String path, Object value) {
        items.add(new JsonPatchItem(JsonPatchOperation.test, path, value));
    }

    /**
     * Adds an operation that moves a value from one path to another.
     *
     * @param from the source JSON Pointer path
     * @param path the destination JSON Pointer path
     */
    public void move(String from, String path) {
        items.add(new JsonPatchItem(JsonPatchOperation.move, path, from));
    }

    /**
     * Adds an operation that copies a value from one path to another.
     *
     * @param from the source JSON Pointer path
     * @param path the destination JSON Pointer path
     */
    public void copy(String from, String path) {
        items.add(new JsonPatchItem(JsonPatchOperation.copy, path, from));
    }

    /**
     * Serializes this patch as a JSON array.
     *
     * @return the JSON representation of this patch
     */
    @Override
    public String toString() {
        JSONArray a = new JSONArray();
        items.forEach(i -> a.put(new JSONObject(i.toString())));
        return a.toString();
    }

    /**
     * Serializes this patch as a JSON array using the given mapper for operation values.
     *
     * @param objectMapper the mapper used to serialize operation values
     * @return the JSON representation of this patch
     */
    String toString(ObjectMapper objectMapper) {
        JSONArray a = new JSONArray();
        items.forEach(i -> a.put(new JSONObject(i.toString(objectMapper))));
        return a.toString();
    }

    /**
     * Returns the operations in this patch in insertion order.
     *
     * <p>The returned collection cannot be used to modify this patch.
     *
     * @return an unmodifiable collection of patch operations
     */
    public Collection<JsonPatchItem> getOperations(){
        return Collections.unmodifiableList(items);
    }
}
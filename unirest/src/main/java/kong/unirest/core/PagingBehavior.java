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

/**
 * Indicates the behavior asPaged will take based on rules
 * You can use this to check if the paging should continue.
 *
 * This is also your opportunity to modify the full request object before it has been executed
 *
 * The default behavior is STOP_ON_ORIGIN_CHANGE
 * which will stop the paging if the origin (scheme, port, domain) changes
 */
@FunctionalInterface
public interface PagingBehavior {

    /**
     * Stop if the origin changes, meaning any change in scheme, or domain
     * This is the default rule
     */
    PagingBehavior STOP_ON_ORIGIN_CHANGE = (originPath, nextPath, nextRequest) -> originPath.isSameOrigin(nextPath);

    /**
     * Continue. If you allow this in production please consider that all headers from the last request
     * will be forwarded including credentials.
     */
    PagingBehavior CONTINUE = (originPath, nextPath, nextRequest) -> true;

    /**
     * A method to indicate if the paged request should continue or not.
     * It also gives an opportunity to modify the request
     * @param originPath the original path that started the whole thing
     * @param nextPath the next path to follow
     * @param nextRequest the next request
     * @return a boolean indicating if the request should continue to be executed. Returning false will stop the chain
     */
    boolean accept(Path originPath, Path nextPath, HttpRequest<?> nextRequest);
}


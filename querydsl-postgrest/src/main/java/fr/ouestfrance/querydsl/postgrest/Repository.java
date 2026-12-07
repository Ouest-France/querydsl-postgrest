package fr.ouestfrance.querydsl.postgrest;

import fr.ouestfrance.querydsl.postgrest.model.*;
import fr.ouestfrance.querydsl.postgrest.model.exceptions.PostgrestRequestException;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Repository interface
 *
 * @param <T> type of return object
 */
public interface Repository<T> {

    /**
     * Search from criteria object
     *
     * @param criteria search criteria
     * @return page result
     */
    default Page<T> search(Object criteria) {
        return search(criteria, Pageable.unPaged());
    }

    /**
     * Search from criteria object as stream
     *
     * @param criteria search criteria
     * @return stream result
     */
    default Stream<T> searchAsStream(Object criteria) {
        return searchAsStream(criteria, 0, null);
    }

    /**
     * Count all items
     *
     * @return count result
     */
    default long count() {
        return count(null);
    }

    /**
     * Count from criteria object.
     * <p>
     * No per-request headers: unlike the other methods, there is no overload taking headers.
     *
     * @param criteria search criteria
     * @return count result
     */
    long count(Object criteria);

    /**
     * Search from criteria object with pagination
     *
     * @param criteria search criteria
     * @param pageable pagination data
     * @return page result
     */
    default Page<T> search(Object criteria, Pageable pageable) {
        return search(criteria, pageable, Map.of());
    }

    /**
     * Search from criteria object with pagination
     *
     * @param criteria search criteria
     * @param pageable pagination data
     * @param headers  additional headers of the request, appended to the ones declared with {@code @Header}
     * @return page result
     */
    Page<T> search(Object criteria, Pageable pageable, Map<String, List<String>> headers);

    /**
     * Search from criteria object as lazy stream
     *
     * @param criteria search criteria
     * @param pageSize page size (default 1000)
     * @param sort     sort
     * @return stream result
     */
    default Stream<T> searchAsStream(Object criteria, int pageSize, Sort sort) {
        return searchAsStream(criteria, pageSize, sort, Map.of());
    }

    /**
     * Search from criteria object as lazy stream
     *
     * @param criteria search criteria
     * @param pageSize page size (default 1000)
     * @param sort     sort
     * @param headers  additional headers of every request, appended to the ones declared with {@code @Header}
     * @return stream result
     */
    Stream<T> searchAsStream(Object criteria, int pageSize, Sort sort, Map<String, List<String>> headers);

    /**
     * Find one object using criteria, method can return one or empty
     *
     * @param criteria search criteria
     * @return Optional result
     * @throws PostgrestRequestException when search criteria result gave more than one item
     */
    default Optional<T> findOne(Object criteria) {
        return findOne(criteria, Map.of());
    }

    /**
     * Find one object using criteria, method can return one or empty
     *
     * @param criteria search criteria
     * @param headers  additional headers of the request, appended to the ones declared with {@code @Header}
     * @return Optional result
     * @throws PostgrestRequestException when search criteria result gave more than one item
     */
    Optional<T> findOne(Object criteria, Map<String, List<String>> headers);

    /**
     * Get one object using criteria, method should return the response
     *
     * @param criteria search criteria
     * @return Result object
     * @throws PostgrestRequestException no element found, or more than one item
     */
    default T getOne(Object criteria) {
        return getOne(criteria, Map.of());
    }

    /**
     * Get one object using criteria, method should return the response
     *
     * @param criteria search criteria
     * @param headers  additional headers of the request, appended to the ones declared with {@code @Header}
     * @return Result object
     * @throws PostgrestRequestException no element found, or more than one item
     */
    T getOne(Object criteria, Map<String, List<String>> headers);

    /**
     * Post a value
     *
     * @param value to post
     * @return value inserted
     */
    default T post(Object value) {
        BulkResponse<T> post = post(List.of(value));
        if (post == null) {
            return null;
        }
        return post.stream().findFirst().orElse(null);
    }

    /**
     * Post multiple values
     *
     * @param values values to post
     * @return values inserted
     */
    default BulkResponse<T> post(List<Object> values) {
        return post(values, new BulkOptions());
    }

    /**
     * Post multiple values
     *
     * @param values  values to post
     * @param headers additional headers of the request, appended to the ones declared with {@code @Header}
     * @return values inserted
     */
    default BulkResponse<T> post(List<Object> values, Map<String, List<String>> headers) {
        return post(values, new BulkOptions(), headers);
    }

    /**
     * Post multiple values with bulkMode
     *
     * @param value   values to post
     * @param options bulk options
     * @return bulk response
     */
    default BulkResponse<T> post(List<Object> value, BulkOptions options) {
        return post(value, options, Map.of());
    }

    /**
     * Post multiple values with bulkMode
     *
     * @param value   values to post
     * @param options bulk options
     * @param headers additional headers of the request, appended to the ones declared with {@code @Header}
     * @return bulk response
     */
    BulkResponse<T> post(List<Object> value, BulkOptions options, Map<String, List<String>> headers);

    /**
     * Upsert a value
     *
     * @param value to upsert
     * @return inserted or updated value
     */
    default T upsert(Object value) {
        BulkResponse<T> upsert = upsert(List.of(value));
        if (upsert == null) {
            return null;
        }
        return upsert.stream().findFirst().orElse(null);
    }

    /**
     * Upsert multiple values
     *
     * @param values values to upsert
     * @return values inserted or updated
     */
    default BulkResponse<T> upsert(List<Object> values) {
        return upsert(values, new BulkOptions());
    }

    /**
     * Upsert multiple values
     *
     * @param values  values to upsert
     * @param headers additional headers of the request, appended to the ones declared with {@code @Header}
     * @return values inserted or updated
     */
    default BulkResponse<T> upsert(List<Object> values, Map<String, List<String>> headers) {
        return upsert(values, new BulkOptions(), headers);
    }

    /**
     * Upsert multiple values with bulkMode
     *
     * @param values  values to upsert
     * @param options bulk options
     * @return bulk response
     */
    default BulkResponse<T> upsert(List<Object> values, BulkOptions options) {
        return upsert(values, options, Map.of());
    }

    /**
     * Upsert multiple values with bulkMode
     *
     * @param values  values to upsert
     * @param options bulk options
     * @param headers additional headers of the request, appended to the ones declared with {@code @Header}
     * @return bulk response
     */
    BulkResponse<T> upsert(List<Object> values, BulkOptions options, Map<String, List<String>> headers);

    /**
     * Update multiple body
     *
     * @param criteria criteria data
     * @param body     to update
     * @return list of patched object
     */
    default BulkResponse<T> patch(Object criteria, Object body) {
        return patch(criteria, body, new BulkOptions());
    }

    /**
     * Update multiple body
     *
     * @param criteria criteria data
     * @param body     to update
     * @param options  bulk options
     * @return list of patched object
     */
    default BulkResponse<T> patch(Object criteria, Object body, BulkOptions options) {
        return patch(criteria, body, options, Map.of());
    }

    /**
     * Update multiple body
     *
     * @param criteria criteria data
     * @param body     to update
     * @param options  bulk options
     * @param headers  additional headers of the request, appended to the ones declared with {@code @Header}
     * @return list of patched object
     */
    BulkResponse<T> patch(Object criteria, Object body, BulkOptions options, Map<String, List<String>> headers);


    /**
     * Delete items using criteria
     *
     * @param criteria criteria to create deletion query
     * @return list of deleted items
     */
    default BulkResponse<T> delete(Object criteria) {
        return delete(criteria, new BulkOptions());
    }

    /**
     * Delete items using criteria
     *
     * @param criteria criteria to create deletion query
     * @param options  bulk options
     * @return list of deleted items
     */
    default BulkResponse<T> delete(Object criteria, BulkOptions options) {
        return delete(criteria, options, Map.of());
    }

    /**
     * Delete items using criteria
     *
     * @param criteria criteria to create deletion query
     * @param options  bulk options
     * @param headers  additional headers of the request, appended to the ones declared with {@code @Header}
     * @return list of deleted items
     */
    BulkResponse<T> delete(Object criteria, BulkOptions options, Map<String, List<String>> headers);
}

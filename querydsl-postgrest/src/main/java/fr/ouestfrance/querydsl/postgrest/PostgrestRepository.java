package fr.ouestfrance.querydsl.postgrest;

import fr.ouestfrance.querydsl.postgrest.annotations.Header;
import fr.ouestfrance.querydsl.postgrest.annotations.OnConflict;
import fr.ouestfrance.querydsl.postgrest.annotations.PostgrestConfiguration;
import fr.ouestfrance.querydsl.postgrest.model.*;
import fr.ouestfrance.querydsl.postgrest.model.exceptions.MissingConfigurationException;
import fr.ouestfrance.querydsl.postgrest.model.exceptions.PostgrestRequestException;
import fr.ouestfrance.querydsl.postgrest.model.impl.CountFilter;
import fr.ouestfrance.querydsl.postgrest.model.impl.LimitFilter;
import fr.ouestfrance.querydsl.postgrest.model.impl.OrderFilter;
import fr.ouestfrance.querydsl.postgrest.model.impl.SelectFilter;
import fr.ouestfrance.querydsl.postgrest.services.BulkExecutorService;
import fr.ouestfrance.querydsl.postgrest.services.ext.PostgrestQueryProcessorService;
import fr.ouestfrance.querydsl.postgrest.utils.FilterUtils;
import fr.ouestfrance.querydsl.service.ext.QueryDslProcessorService;

import java.lang.reflect.ParameterizedType;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Stream;

import static fr.ouestfrance.querydsl.postgrest.annotations.Header.Method.*;
import static fr.ouestfrance.querydsl.postgrest.model.PageRequests.DEFAULT_PAGE_SIZE;
import static fr.ouestfrance.querydsl.postgrest.utils.FilterUtils.toMap;

/**
 * Postgrest repository implementation
 *
 * @param <T> type of returned entity
 */
public class PostgrestRepository<T> implements Repository<T> {

    public static final String ON_CONFLICT_QUERY_PARAMS = "on_conflict";
    private final QueryDslProcessorService<Filter> processorService = new PostgrestQueryProcessorService();
    private final BulkExecutorService bulkService = new BulkExecutorService();
    private final PostgrestConfiguration annotation;
    private final Map<Header.Method, Map<String, List<String>>> headersMap = new EnumMap<>(Header.Method.class);
    private final PostgrestClient client;
    private Class<T> clazz;

    /**
     * Postgrest Repository constructor
     *
     * @param client webClient adapter
     */
    public PostgrestRepository(PostgrestClient client) {
        this.client = client;
        if (!getClass().isAnnotationPresent(PostgrestConfiguration.class)) {
            throw new MissingConfigurationException(getClass(),
                    "Missing annotation " + PostgrestConfiguration.class.getSimpleName());
        }
        annotation = getClass().getAnnotation(PostgrestConfiguration.class);
        // Create headerMap
        Arrays.stream(getClass().getAnnotationsByType(Header.class))
                .forEach(header -> Arrays.stream(header.methods())
                        .forEach(method ->
                                headersMap.computeIfAbsent(method, x -> new LinkedHashMap<>())
                                        .computeIfAbsent(header.key(), x -> new ArrayList<>())
                                        .addAll(Arrays.asList(header.value()))
                        )
                );

        if (getClass().getGenericSuperclass() instanceof ParameterizedType type) {
            //noinspection unchecked
            clazz = (Class<T>) type.getActualTypeArguments()[0];
        }

    }

    @Override
    public Page<T> search(Object criteria, Pageable pageable) {
        return search(criteria, pageable, Map.of());
    }

    private Page<T> search(Object criteria, Pageable pageable, Map<String, List<String>> extraHeaders) {
        List<Filter> queryParams = processorService.process(criteria);
        Map<String, List<String>> headers = headerMap(Header.Method.GET, extraHeaders);
        // Add pageable if present
        if (pageable.getPageSize() > 0 && pageable.getPageNumber() >= 0) {
            headers.put("Range-Unit", List.of("items"));
            headers.put("Range", List.of(pageable.toRange()));
        } else if (pageable.getPageSize() > 0) {
            // If only page size, then add limit query param
            queryParams.add(LimitFilter.of(pageable.getPageSize()));
        }
        headers.computeIfAbsent(Prefer.HEADER, x -> new ArrayList<>())
                .add("count=" + annotation.countStrategy().name().toLowerCase());
        // Add sort if present
        if (pageable.getSort() != null) {
            queryParams.add(OrderFilter.of(pageable.getSort()));
        }
        // Add select criteria
        getSelects(criteria).ifPresent(queryParams::add);
        RangeResponse<T> response = client.search(annotation.resource(), toMap(queryParams), headers, clazz);

        int pageSize = Optional.of(pageable)
                .filter(Pageable::hasSize)
                .map(Pageable::getPageSize)
                .orElse(response.getPageSize());
        // Compute PageResponse
        return new PageImpl<>(response.data(), pageable, response.getTotalElements(), (int) Math.ceil((double) response.getTotalElements() / pageSize));
    }

    @Override
    public Stream<T> searchAsStream(Object criteria, int pageSize, Sort sort) {
        return searchAsStream(criteria, pageSize, sort, Map.of());
    }

    private Stream<T> searchAsStream(Object criteria, int pageSize, Sort sort, Map<String, List<String>> extraHeaders) {
        Function<PageRequest, Page<T>> function = pageRequest -> search(criteria, pageRequest, extraHeaders);
        return PageRequests.collect(function, new PageCollector.PageCollectorOptions(pageSize > 0 ? pageSize : DEFAULT_PAGE_SIZE, sort)).toStream();
    }


    @Override
    public long count(Object criteria) {
        List<Filter> queryParams = processorService.process(criteria);
        queryParams.add(CountFilter.of());
        return client.count(annotation.resource(), toMap(queryParams));
    }


    @Override
    public BulkResponse<T> post(List<Object> values) {
        return post(values, Map.of());
    }

    private BulkResponse<T> post(List<Object> values, Map<String, List<String>> extraHeaders) {
        return client.post(annotation.resource(), new HashMap<>(), values, headerMap(UPSERT, extraHeaders), clazz);
    }

    @Override
    public BulkResponse<T> post(List<Object> values, BulkOptions options) {
        return post(values, options, Map.of());
    }

    private BulkResponse<T> post(List<Object> values, BulkOptions options, Map<String, List<String>> extraHeaders) {
        // Add return representation headers only
        return bulkService.execute(x -> client.post(annotation.resource(), new HashMap<>(), values, x.getHeaders(), clazz),
                BulkRequest.builder().headers(headerMap(UPSERT, extraHeaders)).build(),
                options);
    }

    @Override
    public BulkResponse<T> upsert(List<Object> values) {
        return upsert(values, Map.of());
    }

    private BulkResponse<T> upsert(List<Object> values, Map<String, List<String>> extraHeaders) {
        return client.post(annotation.resource(), getUpsertQueryParams(), values, getUpsertHeaderMap(extraHeaders), clazz);
    }

    @Override
    public BulkResponse<T> upsert(List<Object> values, BulkOptions options) {
        return upsert(values, options, Map.of());
    }

    private BulkResponse<T> upsert(List<Object> values, BulkOptions options, Map<String, List<String>> extraHeaders) {
        // Add return representation headers only
        return bulkService.execute(x -> client.post(annotation.resource(), getUpsertQueryParams(), values, x.getHeaders(), clazz),
                BulkRequest.builder().headers(getUpsertHeaderMap(extraHeaders)).build(),
                options);
    }

    /**
     * Retrieve on conflict query params
     *
     * @return map of query params for on conflict if annotation OnConflict is present otherwise empty map
     */
    private Map<String, List<String>> getUpsertQueryParams() {
        OnConflict onConflict = this.getClass().getAnnotation(OnConflict.class);
        if (Objects.nonNull(onConflict)) {
            return Map.of(ON_CONFLICT_QUERY_PARAMS, List.of(String.join(",", onConflict.columnNames())));
        }
        return Collections.emptyMap();
    }

    /**
     * Retrieve header map for upsert
     *
     * @param extraHeaders additional headers of the request
     * @return map of headers for upsert
     */
    private Map<String, List<String>> getUpsertHeaderMap(Map<String, List<String>> extraHeaders) {
        Map<String, List<String>> headerMap = headerMap(UPSERT, extraHeaders);
        headerMap.computeIfAbsent(Prefer.HEADER, x -> new ArrayList<>())
                .add(Prefer.Resolution.MERGE_DUPLICATES);
        return headerMap;
    }

    @Override
    public BulkResponse<T> patch(Object criteria, Object body, BulkOptions options) {
        return patch(criteria, body, options, Map.of());
    }

    private BulkResponse<T> patch(Object criteria, Object body, BulkOptions options, Map<String, List<String>> extraHeaders) {
        List<Filter> filters = processorService.process(criteria);
        getSelects(criteria).ifPresent(filters::add);
        return bulkService.execute(x -> client.patch(annotation.resource(), toMap(filters), body, x.getHeaders(), clazz),
                BulkRequest.builder().headers(headerMap(PATCH, extraHeaders)).build(),
                options);
    }


    @Override
    public BulkResponse<T> delete(Object criteria, BulkOptions options) {
        return delete(criteria, options, Map.of());
    }

    private BulkResponse<T> delete(Object criteria, BulkOptions options, Map<String, List<String>> extraHeaders) {
        List<Filter> filters = processorService.process(criteria);
        getSelects(criteria).ifPresent(filters::add);
        return bulkService.execute(x -> client.delete(annotation.resource(), toMap(filters), x.getHeaders(), clazz),
                BulkRequest.builder().headers(headerMap(DELETE, extraHeaders)).build(),
                options);
    }

    /**
     * Extract selection on criteria and class
     *
     * @param criteria search criteria
     * @return attributes
     */
    private Optional<Filter> getSelects(Object criteria) {
        return Optional.of(FilterUtils.getSelectAttributes(this, criteria))
                .filter(x -> !x.isEmpty())
                .map(SelectFilter::of);
    }

    /**
     * Find one object using criteria, method can return one or empty
     *
     * @param criteria search criteria
     * @return Optional result
     * @throws PostgrestRequestException when search criteria result gave more than one item
     */
    @Override
    public Optional<T> findOne(Object criteria) {
        return findOne(criteria, Map.of());
    }

    private Optional<T> findOne(Object criteria, Map<String, List<String>> extraHeaders) {
        List<Filter> queryParams = processorService.process(criteria);
        Map<String, List<String>> headers = headerMap(Header.Method.GET, extraHeaders);

        // Add select criteria
        getSelects(criteria).ifPresent(queryParams::add);
        RangeResponse<T> search = client.search(annotation.resource(), toMap(queryParams), headers, clazz);

        if (search.getTotalElements() > 1) {
            throw new PostgrestRequestException(annotation.resource(),
                    "Search with params " + criteria + " must found only one result, but found " + search.getTotalElements() + " results");
        }
        return search.data().stream().findFirst();
    }

    /**
     * Get one object using criteria, method should return the response
     *
     * @param criteria search criteria
     * @return Result object
     * @throws PostgrestRequestException no element found, or more than one item
     */
    @Override
    public T getOne(Object criteria) {
        return getOne(criteria, Map.of());
    }

    private T getOne(Object criteria, Map<String, List<String>> extraHeaders) {
        return findOne(criteria, extraHeaders).orElseThrow(
                () -> new PostgrestRequestException(annotation.resource(),
                        "Search with params " + criteria + " must return one result, but found 0"));
    }

    /**
     * Retrieve headerMap for a specific method
     *
     * @param method       method
     * @param extraHeaders additional headers of the request, appended to the ones declared with {@link Header}
     * @return header map
     */
    private Map<String, List<String>> headerMap(Header.Method method, Map<String, List<String>> extraHeaders) {
        Map<String, List<String>> map = new LinkedHashMap<>();
        Optional.ofNullable(headersMap.get(method))
                .ifPresent(headerMap -> headerMap.forEach((key, value) -> map.computeIfAbsent(key, x -> new ArrayList<>()).addAll(value)));
        extraHeaders.forEach((key, value) -> map.computeIfAbsent(key, x -> new ArrayList<>()).addAll(value));
        return map;
    }

    /**
     * Create a view of this repository sending additional headers on every request it makes.
     * <p>
     * The headers are appended to the ones declared with {@link Header} (same key: values are added, nothing is replaced).
     * This repository is left unchanged, the returned view is immutable and thread-safe.
     * <p>
     * Headers are not sent by {@link Repository#count(Object)}: {@link PostgrestClient#count} has no headers parameter.
     *
     * @param headers headers to send, by name
     * @return a view of this repository sending these headers
     */
    public WithHeaders<T> withHeaders(Map<String, List<String>> headers) {
        return new WithHeaders<>(this, copyOf(headers));
    }

    /**
     * Create a view of this repository sending an additional header on every request it makes.
     *
     * @param key    header name
     * @param values header values
     * @return a view of this repository sending this header
     * @see #withHeaders(Map)
     */
    public WithHeaders<T> withHeader(String key, String... values) {
        return withHeaders(Map.of(key, List.of(values)));
    }

    private static Map<String, List<String>> copyOf(Map<String, List<String>> headers) {
        Map<String, List<String>> copy = new LinkedHashMap<>();
        headers.forEach((key, values) -> copy.put(Objects.requireNonNull(key), List.copyOf(values)));
        return Collections.unmodifiableMap(copy);
    }

    /**
     * View of a {@link PostgrestRepository} sending additional headers on every request.
     * Immutable: {@link #withHeaders(Map)} and {@link #withHeader(String, String...)} return a new view.
     * Headers are not sent by {@link #count(Object)}, see {@link PostgrestRepository#withHeaders(Map)}.
     *
     * @param <T> type of returned entity
     */
    public static final class WithHeaders<T> implements Repository<T> {

        private final PostgrestRepository<T> repository;
        private final Map<String, List<String>> headers;

        private WithHeaders(PostgrestRepository<T> repository, Map<String, List<String>> headers) {
            this.repository = repository;
            this.headers = headers;
        }

        /**
         * Create a view sending these headers in addition to the ones of this view (same key: values are added)
         *
         * @param additionalHeaders headers to send, by name
         * @return a new view
         */
        public WithHeaders<T> withHeaders(Map<String, List<String>> additionalHeaders) {
            Map<String, List<String>> merged = new LinkedHashMap<>();
            headers.forEach((key, values) -> merged.put(key, new ArrayList<>(values)));
            copyOf(additionalHeaders).forEach((key, values) -> merged.computeIfAbsent(key, x -> new ArrayList<>()).addAll(values));
            return new WithHeaders<>(repository, copyOf(merged));
        }

        /**
         * Create a view sending this header in addition to the ones of this view (same key: values are added)
         *
         * @param key    header name
         * @param values header values
         * @return a new view
         */
        public WithHeaders<T> withHeader(String key, String... values) {
            return withHeaders(Map.of(key, List.of(values)));
        }

        @Override
        public long count(Object criteria) {
            return repository.count(criteria);
        }

        @Override
        public Page<T> search(Object criteria, Pageable pageable) {
            return repository.search(criteria, pageable, headers);
        }

        @Override
        public Stream<T> searchAsStream(Object criteria, int pageSize, Sort sort) {
            return repository.searchAsStream(criteria, pageSize, sort, headers);
        }

        @Override
        public Optional<T> findOne(Object criteria) {
            return repository.findOne(criteria, headers);
        }

        @Override
        public T getOne(Object criteria) {
            return repository.getOne(criteria, headers);
        }

        @Override
        public BulkResponse<T> post(List<Object> values) {
            return repository.post(values, headers);
        }

        @Override
        public BulkResponse<T> post(List<Object> values, BulkOptions options) {
            return repository.post(values, options, headers);
        }

        @Override
        public BulkResponse<T> upsert(List<Object> values) {
            return repository.upsert(values, headers);
        }

        @Override
        public BulkResponse<T> upsert(List<Object> values, BulkOptions options) {
            return repository.upsert(values, options, headers);
        }

        @Override
        public BulkResponse<T> patch(Object criteria, Object body, BulkOptions options) {
            return repository.patch(criteria, body, options, headers);
        }

        @Override
        public BulkResponse<T> delete(Object criteria, BulkOptions options) {
            return repository.delete(criteria, options, headers);
        }
    }
}

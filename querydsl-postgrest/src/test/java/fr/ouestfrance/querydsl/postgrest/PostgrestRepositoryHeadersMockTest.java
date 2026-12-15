package fr.ouestfrance.querydsl.postgrest;

import fr.ouestfrance.querydsl.postgrest.app.Post;
import fr.ouestfrance.querydsl.postgrest.app.PostRepository;
import fr.ouestfrance.querydsl.postgrest.model.BulkOptions;
import fr.ouestfrance.querydsl.postgrest.model.BulkResponse;
import fr.ouestfrance.querydsl.postgrest.model.RangeResponse;
import fr.ouestfrance.querydsl.postgrest.model.Pageable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

class PostgrestRepositoryHeadersMockTest extends AbstractRepositoryMockTest {

    private static final String HEADER = "X-Request-Id";

    @Mock
    private PostgrestClient client;

    private PostgrestRepository<Post> repository;

    @BeforeEach
    void beforeEach() {
        repository = new PostRepository(client);
    }

    private static final Map<String, List<String>> HEADERS = Map.of(HEADER, List.of("abc"));

    @Test
    void shouldSendHeadersOnUpsertAndKeepRepositoryConfiguration() {
        ArgumentCaptor<Map<String, List<String>>> queryCaptor = multiMapCaptor();
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.post(anyString(), queryCaptor.capture(), any(), headerCaptor.capture(), eq(Post.class))).thenReturn(BulkResponse.of(new Post()));

        repository.upsert(List.of(new Post()), Map.of(HEADER, List.of("abc"), "X-Custom", List.of("a", "b")));

        Map<String, List<String>> headers = headerCaptor.getValue();
        assertEquals(List.of("abc"), headers.get(HEADER));
        assertEquals(List.of("a", "b"), headers.get("X-Custom"));
        // headers declared with @Header are kept
        assertEquals(List.of("return=representation", "resolution=merge-duplicates"), headers.get("Prefer"));
        // @OnConflict is kept
        assertEquals(List.of("id,title"), queryCaptor.getValue().get("on_conflict"));
    }

    @Test
    void shouldAppendHeaderToTheOnesDeclaredWithHeaderAnnotation() {
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.post(anyString(), any(), any(), headerCaptor.capture(), eq(Post.class))).thenReturn(BulkResponse.of(new Post()));

        repository.post(List.of(new Post()), Map.of("Prefer", List.of("tx=rollback")));

        List<String> prefer = headerCaptor.getValue().get("Prefer");
        assertTrue(prefer.contains("return=representation"));
        assertTrue(prefer.contains("tx=rollback"));
    }

    @Test
    void shouldNotKeepHeadersBetweenCalls() {
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.post(anyString(), any(), any(), headerCaptor.capture(), eq(Post.class))).thenReturn(BulkResponse.of(new Post()));

        repository.upsert(List.of(new Post()), HEADERS);
        repository.upsert(new Post());

        assertTrue(headerCaptor.getAllValues().get(0).containsKey(HEADER));
        assertFalse(headerCaptor.getAllValues().get(1).containsKey(HEADER));
    }

    @Test
    void shouldNotModifyTheGivenMap() {
        when(client.post(anyString(), any(), any(), any(), eq(Post.class))).thenReturn(BulkResponse.of(new Post()));
        Map<String, List<String>> headers = new LinkedHashMap<>();
        headers.put("Prefer", new ArrayList<>(List.of("tx=rollback")));

        repository.upsert(List.of(new Post()), headers);

        assertEquals(List.of("tx=rollback"), headers.get("Prefer"));
    }

    @Test
    void shouldSendHeadersOnPost() {
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.post(anyString(), any(), any(), headerCaptor.capture(), eq(Post.class))).thenReturn(BulkResponse.of(new Post()));

        repository.post(List.of(new Post()), HEADERS);

        assertEquals(List.of("abc"), headerCaptor.getValue().get(HEADER));
    }

    @Test
    void shouldSendHeadersOnBulkPost() {
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.post(anyString(), any(), any(), headerCaptor.capture(), eq(Post.class))).thenReturn(BulkResponse.of(new Post()));

        repository.post(List.of(new Post()), new BulkOptions(), HEADERS);

        assertEquals(List.of("abc"), headerCaptor.getValue().get(HEADER));
    }

    @Test
    void shouldSendHeadersOnBulkUpsert() {
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.post(anyString(), any(), any(), headerCaptor.capture(), eq(Post.class))).thenReturn(BulkResponse.of(new Post()));

        repository.upsert(List.of(new Post()), new BulkOptions(), HEADERS);

        assertEquals(List.of("abc"), headerCaptor.getValue().get(HEADER));
    }

    @Test
    void shouldSendHeadersOnPatch() {
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.patch(anyString(), any(), any(), headerCaptor.capture(), eq(Post.class))).thenReturn(BulkResponse.of(new Post()));

        repository.patch(new Object(), new Post(), new BulkOptions(), HEADERS);

        assertEquals(List.of("abc"), headerCaptor.getValue().get(HEADER));
    }

    @Test
    void shouldSendHeadersOnDelete() {
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.delete(anyString(), any(), headerCaptor.capture(), eq(Post.class))).thenReturn(BulkResponse.of(new Post()));

        repository.delete(new Object(), new BulkOptions(), HEADERS);

        assertEquals(List.of("abc"), headerCaptor.getValue().get(HEADER));
    }

    @Test
    void shouldSendHeadersOnSearchAndKeepSelect() {
        ArgumentCaptor<Map<String, List<String>>> queryCaptor = multiMapCaptor();
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.search(anyString(), queryCaptor.capture(), headerCaptor.capture(), eq(Post.class))).thenReturn(RangeResponse.of(new Post()));

        repository.search(new Object(), Pageable.unPaged(), HEADERS);

        assertEquals(List.of("abc"), headerCaptor.getValue().get(HEADER));
        // @Select is kept
        assertEquals(List.of("*,authors(*)"), queryCaptor.getValue().get("select"));
    }

    @Test
    void shouldSendHeadersOnFindOneAndGetOne() {
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.search(anyString(), any(), headerCaptor.capture(), eq(Post.class))).thenReturn(RangeResponse.of(new Post()));

        assertTrue(repository.findOne(new Object(), HEADERS).isPresent());
        assertNotNull(repository.getOne(new Object(), HEADERS));

        assertEquals(2, headerCaptor.getAllValues().size());
        headerCaptor.getAllValues().forEach(headers -> assertEquals(List.of("abc"), headers.get(HEADER)));
    }

    @Test
    void shouldSendHeadersOnSearchAsStream() {
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.search(anyString(), any(), headerCaptor.capture(), eq(Post.class))).thenReturn(RangeResponse.of(new Post()));

        assertEquals(1, repository.searchAsStream(new Object(), 0, null, HEADERS).count());

        headerCaptor.getAllValues().forEach(headers -> assertEquals(List.of("abc"), headers.get(HEADER)));
    }
}

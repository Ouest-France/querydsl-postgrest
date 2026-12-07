package fr.ouestfrance.querydsl.postgrest;

import fr.ouestfrance.querydsl.postgrest.app.Post;
import fr.ouestfrance.querydsl.postgrest.app.PostRepository;
import fr.ouestfrance.querydsl.postgrest.model.BulkOptions;
import fr.ouestfrance.querydsl.postgrest.model.BulkResponse;
import fr.ouestfrance.querydsl.postgrest.model.RangeResponse;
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

class PostgrestRepositoryWithHeadersMockTest extends AbstractRepositoryMockTest {

    private static final String HEADER = "X-Request-Id";

    @Mock
    private PostgrestClient client;

    private PostgrestRepository<Post> repository;

    @BeforeEach
    void beforeEach() {
        repository = new PostRepository(client);
    }

    @Test
    void shouldSendHeadersOnUpsertAndKeepRepositoryConfiguration() {
        ArgumentCaptor<Map<String, List<String>>> queryCaptor = multiMapCaptor();
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.post(anyString(), queryCaptor.capture(), any(), headerCaptor.capture(), eq(Post.class))).thenReturn(BulkResponse.of(new Post()));

        repository.withHeaders(Map.of(HEADER, List.of("abc"), "X-Custom", List.of("a", "b"))).upsert(new Post());

        Map<String, List<String>> headers = headerCaptor.getValue();
        assertEquals(List.of("abc"), headers.get(HEADER));
        assertEquals(List.of("a", "b"), headers.get("X-Custom"));
        // headers declared with @Header are kept
        assertEquals(List.of("return=representation", "resolution=merge-duplicates"), headers.get("Prefer"));
        // @OnConflict is kept
        assertEquals(List.of("id,title"), queryCaptor.getValue().get("on_conflict"));
    }

    @Test
    void shouldSendHeaderWithSeveralValues() {
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.post(anyString(), any(), any(), headerCaptor.capture(), eq(Post.class))).thenReturn(BulkResponse.of(new Post()));

        repository.withHeader(HEADER, "a", "b").upsert(new Post());

        assertEquals(List.of("a", "b"), headerCaptor.getValue().get(HEADER));
    }

    @Test
    void shouldAppendHeaderToTheOnesDeclaredWithHeaderAnnotation() {
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.post(anyString(), any(), any(), headerCaptor.capture(), eq(Post.class))).thenReturn(BulkResponse.of(new Post()));

        repository.withHeader("Prefer", "tx=rollback").post(new Post());

        List<String> prefer = headerCaptor.getValue().get("Prefer");
        assertTrue(prefer.contains("return=representation"));
        assertTrue(prefer.contains("tx=rollback"));
    }

    @Test
    void shouldNotModifyTheOriginalRepository() {
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.post(anyString(), any(), any(), headerCaptor.capture(), eq(Post.class))).thenReturn(BulkResponse.of(new Post()));

        repository.withHeader(HEADER, "abc");
        repository.upsert(new Post());

        assertFalse(headerCaptor.getValue().containsKey(HEADER));
    }

    @Test
    void shouldAccumulateHeadersWhenChained() {
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.post(anyString(), any(), any(), headerCaptor.capture(), eq(Post.class))).thenReturn(BulkResponse.of(new Post()));

        repository.withHeader(HEADER, "abc")
                .withHeader("X-Custom", "a")
                .withHeaders(Map.of(HEADER, List.of("def")))
                .upsert(new Post());

        Map<String, List<String>> headers = headerCaptor.getValue();
        assertEquals(List.of("abc", "def"), headers.get(HEADER));
        assertEquals(List.of("a"), headers.get("X-Custom"));
    }

    @Test
    void shouldNotBeAffectedByLaterChangesOfTheGivenMap() {
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.post(anyString(), any(), any(), headerCaptor.capture(), eq(Post.class))).thenReturn(BulkResponse.of(new Post()));
        Map<String, List<String>> headers = new LinkedHashMap<>();
        headers.put(HEADER, new ArrayList<>(List.of("abc")));

        PostgrestRepository.WithHeaders<Post> view = repository.withHeaders(headers);
        headers.get(HEADER).add("changed");
        headers.put("X-Other", List.of("other"));
        view.upsert(new Post());

        assertEquals(List.of("abc"), headerCaptor.getValue().get(HEADER));
        assertFalse(headerCaptor.getValue().containsKey("X-Other"));
    }

    @Test
    void shouldSendHeadersOnPost() {
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.post(anyString(), any(), any(), headerCaptor.capture(), eq(Post.class))).thenReturn(BulkResponse.of(new Post()));

        repository.withHeader(HEADER, "abc").post(new Post());

        assertEquals(List.of("abc"), headerCaptor.getValue().get(HEADER));
    }

    @Test
    void shouldSendHeadersOnBulkUpsert() {
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.post(anyString(), any(), any(), headerCaptor.capture(), eq(Post.class))).thenReturn(BulkResponse.of(new Post()));

        repository.withHeader(HEADER, "abc").upsert(List.of(new Post()), new BulkOptions());

        assertEquals(List.of("abc"), headerCaptor.getValue().get(HEADER));
    }

    @Test
    void shouldSendHeadersOnPatch() {
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.patch(anyString(), any(), any(), headerCaptor.capture(), eq(Post.class))).thenReturn(BulkResponse.of(new Post()));

        repository.withHeader(HEADER, "abc").patch(new Object(), new Post());

        assertEquals(List.of("abc"), headerCaptor.getValue().get(HEADER));
    }

    @Test
    void shouldSendHeadersOnDelete() {
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.delete(anyString(), any(), headerCaptor.capture(), eq(Post.class))).thenReturn(BulkResponse.of(new Post()));

        repository.withHeader(HEADER, "abc").delete(new Object());

        assertEquals(List.of("abc"), headerCaptor.getValue().get(HEADER));
    }

    @Test
    void shouldSendHeadersOnSearchAndKeepSelect() {
        ArgumentCaptor<Map<String, List<String>>> queryCaptor = multiMapCaptor();
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.search(anyString(), queryCaptor.capture(), headerCaptor.capture(), eq(Post.class))).thenReturn(RangeResponse.of(new Post()));

        repository.withHeader(HEADER, "abc").search(new Object());

        assertEquals(List.of("abc"), headerCaptor.getValue().get(HEADER));
        // @Select is kept
        assertEquals(List.of("*,authors(*)"), queryCaptor.getValue().get("select"));
    }

    @Test
    void shouldSendHeadersOnFindOneAndGetOne() {
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.search(anyString(), any(), headerCaptor.capture(), eq(Post.class))).thenReturn(RangeResponse.of(new Post()));
        PostgrestRepository.WithHeaders<Post> view = repository.withHeader(HEADER, "abc");

        assertTrue(view.findOne(new Object()).isPresent());
        assertNotNull(view.getOne(new Object()));

        assertEquals(2, headerCaptor.getAllValues().size());
        headerCaptor.getAllValues().forEach(headers -> assertEquals(List.of("abc"), headers.get(HEADER)));
    }

    @Test
    void shouldSendHeadersOnSearchAsStream() {
        ArgumentCaptor<Map<String, List<String>>> headerCaptor = multiMapCaptor();
        when(client.search(anyString(), any(), headerCaptor.capture(), eq(Post.class))).thenReturn(RangeResponse.of(new Post()));

        assertEquals(1, repository.withHeader(HEADER, "abc").searchAsStream(new Object()).count());

        headerCaptor.getAllValues().forEach(headers -> assertEquals(List.of("abc"), headers.get(HEADER)));
    }
}

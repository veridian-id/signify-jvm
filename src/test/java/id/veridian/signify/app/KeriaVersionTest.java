package id.veridian.signify.app;

import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.RecordedRequest;
import id.veridian.signify.app.clienting.KeriaVersion;
import id.veridian.signify.app.clienting.SignifyClient;
import id.veridian.signify.cesr.exception.InvalidValueException;
import id.veridian.signify.exception.KeriaVersionException;
import id.veridian.signify.exception.KeriaVersionException.Reason;
import id.veridian.signify.exception.SignifyAgentException;
import id.veridian.signify.generated.keria.model.Tier;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

public class KeriaVersionTest extends BaseMockServerTest {

    private SignifyClient client() {
        return new SignifyClient(url, bran, Tier.LOW, bootUrl, null, KeriaVersion.MIN_KERIA_VERSION);
    }

    private void respond(MockResponse version, MockResponse other) {
        mockWebServer.setDispatcher(new Dispatcher() {
            @NotNull
            @Override
            public MockResponse dispatch(RecordedRequest request) {
                return "/version".equals(request.getPath()) ? version : other;
            }
        });
    }

    private static String minimumSentWith(RecordedRequest request) {
        return request.getHeader("Keria-Min-Version");
    }

    @ParameterizedTest
    @CsvSource({
        "1.0.0, 1.0.0, true",
        "1.10.0, 1.9.0, true",
        "1.1.0, 1.0.5, true",
        "1.0.0, 1.0.1, false",
        "2.0.0, 1.0.0, false",
        "1.0.0, 2.0.0, false",
        "1.1.0-rc1, 1.1.0, true",
        "1.1.0-rc1, 1.1.0-rc2, true",
        "1.0.0+build.5, 1.0.0, true",
        "1.0.0, 1.1.0-rc1, false",
        "2.0.0-rc1, 1.0.0, false",
        "1.0, 1.0.0, false",
        "junk, 1.0.0, false",
        "99999999999.0.0, 1.0.0, false",
        ", 1.0.0, false",
    })
    void comparesVersions(String version, String minimum, boolean compatible) {
        assertEquals(compatible, KeriaVersion.isCompatible(version, minimum));
    }

    @ParameterizedTest
    @CsvSource({"2.0.0, CLIENT_OUTDATED, true", "0.9.0, KERIA_OUTDATED, false"})
    void refusesToConnectToAnIncompatibleKeria(String version, Reason reason, boolean clientOutdated) {
        respond(mockVersion(version), new MockResponse());

        KeriaVersionException exception = assertThrows(KeriaVersionException.class, client()::connect);

        assertEquals(Optional.of(version), exception.getAgentVersion());
        assertEquals("1.0.0", exception.getMinKeriaVersion());
        assertEquals(reason, exception.getReason());
        assertEquals(clientOutdated, exception.isClientOutdated());
        assertEquals(1, mockWebServer.getRequestCount());
    }

    @Test
    void doesNotBootAKeriaFromBeforeVersioning() {
        respond(new MockResponse().setResponseCode(401), new MockResponse().setResponseCode(202));

        KeriaVersionException exception = assertThrows(KeriaVersionException.class, client()::boot);

        assertEquals(Reason.KERIA_UNVERSIONED, exception.getReason());
        assertEquals("KERIA does not report a version (requires 1.0.0)", exception.getMessage());
        assertEquals(Optional.empty(), exception.getAgentVersion());
        assertFalse(exception.isClientOutdated());
        assertEquals(1, mockWebServer.getRequestCount());
    }

    @Test
    void reportsAKeriaFromBeforeVersioningToAClientWithoutAMinimum() {
        SignifyClient client = new SignifyClient(url, bran, Tier.LOW, bootUrl, null);
        respond(new MockResponse().setResponseCode(401), new MockResponse());

        KeriaVersionException exception = assertThrows(KeriaVersionException.class, client::version);

        assertEquals(Reason.KERIA_UNVERSIONED, exception.getReason());
        assertEquals("KERIA does not report a version", exception.getMessage());
        assertEquals(Optional.empty(), exception.getAgentVersion());
        assertNull(exception.getMinKeriaVersion());
    }

    @Test
    void reportsOtherVersionFailuresAsTheyAre() {
        respond(new MockResponse().setResponseCode(404), new MockResponse());

        SignifyAgentException exception = assertThrows(SignifyAgentException.class, client()::connect);

        assertEquals(404, exception.getStatusCode());
    }

    @Test
    void sendsTheMinimumToTheAgentButNotToBoot() throws InterruptedException {
        SignifyClient client = client();
        client.boot();
        client.connect();
        client.fetch("/contacts", "GET", null);

        List<RecordedRequest> requests = getRecordedRequests();

        assertEquals(List.of("/version", "/boot", "/version"),
                requests.subList(0, 3).stream().map(RecordedRequest::getPath).toList());
        requests.subList(0, 3).forEach(request -> assertNull(minimumSentWith(request)));
        assertEquals(6, requests.size());
        requests.subList(3, 6).forEach(request -> assertEquals("1.0.0", minimumSentWith(request)));
    }

    @Test
    void skipsTheCheckByDefault() throws InterruptedException {
        SignifyClient client = new SignifyClient(url, bran, Tier.LOW, bootUrl, null);

        client.connect();
        client.fetch("/contacts", "GET", null);

        List<RecordedRequest> requests = getRecordedRequests();
        assertTrue(requests.stream().noneMatch(request -> "/version".equals(request.getPath())));
        requests.forEach(request -> assertNull(minimumSentWith(request)));
    }

    @Test
    void explainsA426WithoutAMinimum() {
        SignifyClient client = new SignifyClient(url, bran, Tier.LOW, bootUrl, null);
        respond(mockVersion("1.0.0"), mockVersion("1.0.0").setResponseCode(426));

        KeriaVersionException exception = assertThrows(KeriaVersionException.class, client::connect);

        assertEquals(Reason.MINIMUM_REQUIRED, exception.getReason());
        assertEquals("KERIA 1.0.0 requires a minimum KERIA version from the client", exception.getMessage());
        assertEquals(Optional.of("1.0.0"), exception.getAgentVersion());
        assertNull(exception.getMinKeriaVersion());
        assertFalse(exception.isClientOutdated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Upgrade Required", "{}", ""})
    void reportsA426WithoutAKeriaVersionAsItIs(String body) {
        SignifyClient withoutMinimum = new SignifyClient(url, bran, Tier.LOW, bootUrl, null);
        SignifyClient withMinimum = client();
        withoutMinimum.connect();
        withMinimum.connect();
        respond(mockVersion("1.0.0"), new MockResponse().setResponseCode(426).setBody(body));

        for (SignifyClient client : List.of(withoutMinimum, withMinimum)) {
            SignifyAgentException exception = assertThrows(
                    SignifyAgentException.class, () -> client.fetch("/contacts", "GET", null));

            assertEquals(426, exception.getStatusCode());
        }
    }

    @Test
    void mapsA426OnAnyRequest() {
        SignifyClient client = client();
        client.connect();
        respond(mockVersion("2.0.0"), mockVersion("2.0.0").setResponseCode(426));

        KeriaVersionException exception = assertThrows(
                KeriaVersionException.class, () -> client.fetch("/contacts", "GET", null));

        assertEquals(Optional.of("2.0.0"), exception.getAgentVersion());
        assertEquals(Reason.CLIENT_OUTDATED, exception.getReason());
        assertTrue(exception.isClientOutdated());
    }

    @Test
    void checksAndSendsAHigherMinimumFromTheClient() throws InterruptedException {
        SignifyClient client = new SignifyClient(url, bran, Tier.LOW, bootUrl, null, "1.1.0");

        assertThrows(KeriaVersionException.class, client::connect);

        cleanUpRequest();
        client.state();
        assertEquals("1.1.0", minimumSentWith(mockWebServer.takeRequest()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.9.0", "2.0.0", "junk"})
    void refusesAnInvalidMinimumFromTheClient(String minimum) {
        assertThrows(InvalidValueException.class,
                () -> new SignifyClient(url, bran, Tier.LOW, bootUrl, null, minimum));
    }
}

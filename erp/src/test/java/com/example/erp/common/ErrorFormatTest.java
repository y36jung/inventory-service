package com.example.erp.common;

import com.example.erp.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@Import(ErrorFormatTest.FailingController.class)
class ErrorFormatTest extends IntegrationTest {

    /** Exists only in this test, to trigger each kind of failure. */
    @RestController
    static class FailingController {

        record Body(int number) {
        }

        @GetMapping("/test/rejected")
        void rejected() {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "The number is wrong.", "number");
        }

        @GetMapping("/test/crash")
        void crash() {
            throw new IllegalStateException("secret internal detail");
        }

        @PostMapping("/test/body")
        void body(@RequestBody Body body) {
        }
    }

    @Test
    void rejectionIncludesCodeMessageAndField() {
        expectError(api.get().uri("/test/rejected").exchange(), 400, """
                {"code": "INVALID_REQUEST", "message": "The number is wrong.", "field": "number"}""");
    }

    @Test
    void unexpectedErrorHidesInternalDetails() {
        expectError(api.get().uri("/test/crash").exchange(), 500, """
                {"code": "INTERNAL_ERROR", "message": "Something went wrong on our side."}""");
    }

    @Test
    void brokenJson() {
        expectError(post(MediaType.APPLICATION_JSON, "{not json"), 400, """
                {"code": "INVALID_REQUEST", "message": "The request couldn't be read."}""");
    }

    @Test
    void wrongContentType() {
        expectError(post(MediaType.TEXT_PLAIN, "hello"), 415, """
                {"code": "UNSUPPORTED_MEDIA_TYPE", "message": "Send the request body as JSON."}""");
    }

    @Test
    void unknownPath() {
        expectError(api.get().uri("/nope").exchange(), 404, """
                {"code": "ENDPOINT_NOT_FOUND", "message": "This endpoint doesn't exist."}""");
    }

    @Test
    void wrongMethod() {
        expectError(api.delete().uri("/test/body").exchange(), 405, """
                {"code": "METHOD_NOT_ALLOWED", "message": "This endpoint doesn't support that method."}""");
    }

    private RestTestClient.ResponseSpec post(MediaType type, String body) {
        return api.post().uri("/test/body").contentType(type).body(body).exchange();
    }

    /** Strict comparison, so an extra or missing property fails the test. */
    private static void expectError(RestTestClient.ResponseSpec response, int status, String json) {
        response.expectStatus().isEqualTo(status)
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(json, JsonCompareMode.STRICT);
    }
}

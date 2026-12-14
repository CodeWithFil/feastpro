package it.codewithfil.festpro.auth;

import static org.assertj.core.api.Assertions.assertThat;

import it.codewithfil.festpro.TestcontainersConfiguration;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.http.converter.HttpMessageNotWritableException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.HandlerExceptionResolver;

/** A browser that leaves a page while the answer is being written is normal: it must not fill the console. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class ClientAbortTest {

    @Autowired
    HandlerExceptionResolver handlerExceptionResolver;

    private void resolve(Exception e) throws IOException {
        var response = new MockHttpServletResponse();
        response.getWriter().write("{}");
        response.flushBuffer();
        handlerExceptionResolver.resolveException(new MockHttpServletRequest("GET", "/api/tables"), response, null, e);
    }

    @Test
    void clientAbortWhileWritingJson_logsNothingAtWarn(CapturedOutput output) throws Exception {
        resolve(new HttpMessageNotWritableException("Could not write JSON",
                new IOException("Connessione interrotta dal software del computer host")));

        assertThat(output.getAll()).doesNotContain("Response already committed");
    }
}

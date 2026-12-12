package it.codewithfil.festpro.printing;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Roles are set in SecurityConfig: the bill PDF is for the cashier and above, the preview for the admin. */
@RestController
class PrintController {

    private final BillPdfService pdfs;

    PrintController(BillPdfService pdfs) {
        this.pdfs = pdfs;
    }

    @GetMapping("/api/bills/{id}/pdf")
    ResponseEntity<byte[]> bill(@PathVariable long id) {
        return pdf(pdfs.billPdf(id), "conto-" + id + ".pdf");
    }

    @GetMapping("/api/admin/festivals/{id}/paper-preview")
    ResponseEntity<byte[]> preview(@PathVariable long id) {
        return pdf(pdfs.previewPdf(id), "anteprima-conto.pdf");
    }

    private static ResponseEntity<byte[]> pdf(byte[] bytes, String name) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(name).build().toString())
                .cacheControl(CacheControl.noStore()).body(bytes);
    }

    /** Generating is read-only, so a failure leaves the bill exactly as it was. */
    @ExceptionHandler(PdfException.class)
    ProblemDetail failed(PdfException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "Non riesco a generare il PDF. Il conto non è cambiato.");
    }
}

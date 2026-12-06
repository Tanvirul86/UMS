package ums.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import ums.model.UnitDocument;
import ums.repo.UnitDocumentRepository;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Optional;

/** Unit documents stored in the database (PDF only), e.g. the TO&amp;E. */
@Service
public class UnitDocumentService {

    /** Same as spring.servlet.multipart.max-file-size. */
    public static final long MAX_BYTES = 5L * 1024 * 1024;

    @Autowired
    private UnitDocumentRepository repository;

    @Transactional(readOnly = true)
    public Optional<UnitDocument> get(String code) {
        Optional<UnitDocument> doc = repository.findByCode(code);
        doc.ifPresent(d -> d.getData()); // load the lazy content inside the transaction
        return doc;
    }

    /** Stores the uploaded PDF under the code, replacing the previous one. Returns an error or null. */
    @Transactional
    public String savePdf(String code, MultipartFile file, Long userId, String userName) {
        if (file == null || file.isEmpty()) return "Choose a PDF file.";
        if (file.getSize() > MAX_BYTES) return "The file is too large (at most 5 MB).";
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            return "The file could not be read.";
        }
        if (bytes.length < 5 || !(bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F' && bytes[4] == '-')) {
            return "Only PDF files can be uploaded.";
        }
        String name = file.getOriginalFilename();
        name = name == null ? "" : name.replaceAll("^.*[\\\\/]", "").replaceAll("[\\r\\n\"]", "").trim();
        if (name.isEmpty()) name = code + ".pdf";
        if (!name.toLowerCase().endsWith(".pdf")) name = name + ".pdf";

        UnitDocument doc = repository.findByCode(code).orElseGet(UnitDocument::new);
        doc.setCode(code);
        doc.setFileName(name.length() > 200 ? name.substring(name.length() - 200) : name);
        doc.setContentType("application/pdf");
        doc.setData(bytes);
        doc.setSizeBytes(bytes.length);
        doc.setUpdatedBy(userId);
        doc.setUpdatedByName(userName);
        doc.setUpdatedAt(LocalDateTime.now());
        repository.save(doc);
        return null;
    }
}

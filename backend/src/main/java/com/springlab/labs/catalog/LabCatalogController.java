package com.springlab.labs.catalog;

import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("demo | seminar")
public class LabCatalogController {
    @GetMapping("/api/v1/labs")
    public List<Lab> list() {
        return List.of(
                new Lab("M00", "Tổng quan", "P0", true, "/"),
                new Lab("M02", "Request Journey", "P0", true, "/labs/rest"),
                new Lab("M03", "Transaction Disaster", "P0", true, "/labs/transaction"),
                new Lab("M04", "JPA Performance Race", "P0", true, "/labs/jpa"),
                new Lab("M01", "Bean Explorer", "P1", false, "/labs/ioc"),
                new Lab("M05", "Security Arena", "P1", false, "/labs/security"),
                new Lab("M06", "AI Backend Doctor", "P2", false, "/labs/ai")
        );
    }

    public record Lab(String id, String title, String priority, boolean available, String path) {
    }
}

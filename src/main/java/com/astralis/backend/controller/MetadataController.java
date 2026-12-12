package com.astralis.backend.controller;

import com.astralis.backend.config.ReferenceData;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/meta")
public class MetadataController {
    private final ReferenceData reference;

    public MetadataController(ReferenceData reference) { this.reference = reference; }

    @GetMapping("/languages")
    List<ReferenceData.Language> languages() { return ReferenceData.LANGUAGES; }

    @GetMapping("/nakshatras")
    List<ReferenceData.Star> nakshatras(@RequestParam(defaultValue = "en") String lang) { return reference.nakshatras(lang); }

    @GetMapping("/traditions")
    List<ReferenceData.NamedValue> traditions() { return reference.traditions(); }

    @GetMapping("/color-guide")
    List<ReferenceData.Color> colors(@RequestParam(defaultValue = "en") String lang) { return reference.colors(lang); }
}

package com.astralis.backend.controller;

import com.astralis.backend.dto.*;
import com.astralis.backend.service.*;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class PanchangController {
    private final PanchangService panchang;
    private final LocationService locations;
    private final CityDirectory cities;

    public PanchangController(PanchangService panchang, LocationService locations, CityDirectory cities) {
        this.panchang = panchang;
        this.locations = locations;
        this.cities = cities;
    }

    @GetMapping("/panchang/nakshatra-windows")
    TimingDtos.BirthResponse birthWindows(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dob,
                                        @RequestParam(required = false) Double lat, @RequestParam(required = false) Double lng,
                                        @RequestParam(required = false) String tz) {
        var place = locations.resolve(new LocationDtos.Request(lat, lng, tz, null, null, null), null).place();
        return new TimingDtos.BirthResponse(dob, place.zone().getId(), panchang.birthWindows(dob, place.zone()));
    }

    @PostMapping("/location/resolve")
    LocationDtos.Response location(@Valid @RequestBody(required = false) LocationDtos.Request body) {
        return locations.resolve(body, null).response();
    }

    @GetMapping("/location/search")
    List<LocationDtos.SearchResult> search(@RequestParam String q) {
        return cities.search(q);
    }
}

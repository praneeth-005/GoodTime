package com.astralis.backend.domain;

import java.time.ZoneId;

public record Place(double latitude, double longitude, ZoneId zone, String label, Tradition tradition) {}

package tech.kood.marquee.domain;

public record Screening(
        long screening_id,
        long film_id,
        String film_title,
        String venue,
        String screening_time) {}

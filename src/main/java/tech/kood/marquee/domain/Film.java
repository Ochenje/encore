package tech.kood.marquee.domain;

import java.util.List;

// A Film is a labelled box. Each label matches a key in the JSON
// the brief shows, so the names are written in snake_case.
public record Film(
        long film_id,              // set by the database, never by the client
        String title,              // required
        int year,                  // must be a positive integer
        String description,        // optional; left as null in list results so it is left out of the JSON
        String created_at,         // set by the server when the film is created
        List<Genre> genres) {}     // the genres this film belongs to
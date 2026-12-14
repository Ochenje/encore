<#import "layout.ftlh" as layout>
<@layout.page title=film.title()>
    <p style="margin-bottom: 1rem;"><a href="/films" style="color: var(--accent); text-decoration: none;">← Back to Films</a></p>
    <div class="card" style="margin-bottom: 1.5rem;">
        <h1>${film.title()} (${film.year()?c})</h1>
        <div style="margin-bottom: 1rem;">
            <#list film.genres() as genre>
                <a class="badge" href="/films?genre=${genre.name()?url}">${genre.name()}</a>
            </#list>
        </div>
        <p>${film.description()!'No synopsis available for this film.'}</p>
    </div>

    <h2 style="margin-bottom: 0.75rem;">Scheduled Screenings</h2>
    <#if screenings?size == 0>
        <p class="meta">No screenings currently scheduled for this film.</p>
    <#else>
        <table>
            <thead>
                <tr>
                    <th>Date &amp; Time (UTC)</th>
                    <th>Venue</th>
                </tr>
            </thead>
            <tbody>
                <#list screenings as s>
                    <tr>
                        <td>${s.screening_time()}</td>
                        <td><a href="/screenings?venue=${s.venue()?url}">${s.venue()}</a></td>
                    </tr>
                </#list>
            </tbody>
        </table>
    </#if>
</@layout.page>

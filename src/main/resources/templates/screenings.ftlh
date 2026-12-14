<#import "layout.ftlh" as layout>
<@layout.page title="Screenings Schedule">
    <h1>Screenings Schedule</h1>

    <form class="filter-form" method="get" action="/screenings">
        <select name="film">
            <option value="">All Films</option>
            <#list films as f>
                <option value="${f.film_id()?c}" <#if (selectedFilm!'') == f.film_id()?c>selected</#if>>
                    ${f.title()}
                </option>
            </#list>
        </select>
        <input type="text" name="venue" placeholder="Venue (e.g. Main Hall)" value="${selectedVenue!''}">
        <input type="date" name="date" value="${selectedDate!''}">
        <button type="submit">Filter</button>
        <a class="reset" href="/screenings">Clear</a>
    </form>

    <#if screenings?size == 0>
        <p class="meta">No screenings found for the selected filters.</p>
    <#else>
        <table>
            <thead>
                <tr>
                    <th>Film</th>
                    <th>Venue</th>
                    <th>Screening Time (UTC)</th>
                </tr>
            </thead>
            <tbody>
                <#list screenings as s>
                    <tr>
                        <td><a href="/films/${s.film_id()?c}">${s.film_title()}</a></td>
                        <td><a href="/screenings?venue=${s.venue()?url}">${s.venue()}</a></td>
                        <td>${s.screening_time()}</td>
                    </tr>
                </#list>
            </tbody>
        </table>
    </#if>

    <div class="pagination">
        <span>Showing page ${page} (${total} total screenings)</span>
        <div>
            <#if (page > 1)>
                <a href="/screenings?page=${page - 1}&film=${(selectedFilm!'')?url}&venue=${(selectedVenue!'')?url}&date=${(selectedDate!'')?url}">Previous</a>
            </#if>
            <#if (page * per_page < total)>
                <a href="/screenings?page=${page + 1}&film=${(selectedFilm!'')?url}&venue=${(selectedVenue!'')?url}&date=${(selectedDate!'')?url}">Next</a>
            </#if>
        </div>
    </div>
</@layout.page>

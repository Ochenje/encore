<#import "layout.ftlh" as layout>
<@layout.page title="Films Catalogue">
    <h1>Films Catalogue</h1>

    <form class="filter-form" method="get" action="/films">
        <input type="text" name="title" placeholder="Search by title..." value="${selectedTitle!''}">
        <select name="genre">
            <option value="">All Genres</option>
            <#list genres as g>
                <option value="${g.name()}" <#if (selectedGenre!'')?lower_case == g.name()?lower_case>selected</#if>>
                    ${g.name()}
                </option>
            </#list>
        </select>
        <input type="number" name="year" placeholder="Year (e.g. 2023)" value="${selectedYear!''}" min="1888" max="2100">
        <button type="submit">Filter</button>
        <a class="reset" href="/films">Clear</a>
    </form>

    <#if films?size == 0>
        <p class="meta">No films matched your filters.</p>
    <#else>
        <div class="grid">
            <#list films as film>
                <article class="card">
                    <h2><a href="/films/${film.film_id()?c}">${film.title()}</a></h2>
                    <div class="meta">Released: ${film.year()?c}</div>
                    <div>
                        <#list film.genres() as genre>
                            <a class="badge" href="/films?genre=${genre.name()?url}">${genre.name()}</a>
                        </#list>
                    </div>
                </article>
            </#list>
        </div>
    </#if>

    <div class="pagination">
        <span>Showing page ${page} (${total} total films)</span>
        <div>
            <#if (page > 1)>
                <a href="/films?page=${page - 1}&title=${(selectedTitle!'')?url}&genre=${(selectedGenre!'')?url}&year=${(selectedYear!'')?url}">Previous</a>
            </#if>
            <#if (page * per_page < total)>
                <a href="/films?page=${page + 1}&title=${(selectedTitle!'')?url}&genre=${(selectedGenre!'')?url}&year=${(selectedYear!'')?url}">Next</a>
            </#if>
        </div>
    </div>
</@layout.page>

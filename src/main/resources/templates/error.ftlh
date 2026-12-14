<#import "layout.ftlh" as layout>
<@layout.page title="Error ${code}">
    <div class="card">
        <h1>${code} · ${message}</h1>
        <p class="meta">Return to the <a href="/films" style="color: var(--accent);">Films Catalogue</a>.</p>
    </div>
</@layout.page>

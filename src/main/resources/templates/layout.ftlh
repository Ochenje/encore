<#macro page title>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>${title} · Encore</title>
    <link rel="stylesheet" href="/static/style.css">
</head>
<body>
<header>
    <a class="brand" href="/films">Encore · Marquee Cinema</a>
    <nav>
        <a href="/films">Films</a>
        <a href="/screenings">Screenings</a>
    </nav>
</header>
<main>
    <#nested>
</main>
</body>
</html>
</#macro>

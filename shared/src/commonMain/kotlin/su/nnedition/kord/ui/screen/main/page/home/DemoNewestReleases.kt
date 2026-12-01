package su.nnedition.kord.ui.screen.main.page.home

import su.nnedition.kord.data.model.Album

// Temporary local content for the home page layout; these IDs are not server catalog IDs.
internal val demoNewestReleases = listOf(
    Album(
        id = "demo-release-1",
        title = "После полуночи",
        artist = "Тихий город",
        songCount = 12,
        year = 2026,
        genre = "Инди",
        accentColor = "#386A80",
    ),
    Album(
        id = "demo-release-2",
        title = "Тёплый свет",
        artist = "Солнечная сторона",
        songCount = 8,
        year = 2026,
        genre = "Поп",
        accentColor = "#AB6738",
    ),
    Album(
        id = "demo-release-3",
        title = "На другой волне",
        artist = "Сигнал",
        songCount = 4,
        year = 2026,
        genre = "Электроника",
        accentColor = "#527968",
    ),
    Album(
        id = "demo-release-4",
        title = "Громче тишины",
        artist = "Встречный ветер",
        songCount = 1,
        year = 2026,
        genre = "Рок",
        accentColor = "#9E4D58",
    ),
)

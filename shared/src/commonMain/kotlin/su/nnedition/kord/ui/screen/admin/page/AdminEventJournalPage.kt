package su.nnedition.kord.ui.screen.admin.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import su.nnedition.kord.data.model.EventJournalEntry
import su.nnedition.kord.data.model.EventJournalSettings
import su.nnedition.kord.data.remote.KordClient
import su.nnedition.kord.ui.screen.common.Page

object AdminEventJournalPage : Page {
    override val title = "Журнал событий"
    override val icon = Icons.Default.History

    @Composable override fun Content(modifier: Modifier) {
        val client = KordClient.default
        val scope = rememberCoroutineScope()
        var events by remember { mutableStateOf<List<EventJournalEntry>>(emptyList()) }
        var cursor by remember { mutableStateOf<String?>(null) }
        var archives by remember { mutableStateOf<List<String>>(emptyList()) }
        var settings by remember { mutableStateOf<EventJournalSettings?>(null) }
        var period by remember { mutableStateOf("") }
        var to by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("") }
        var initiator by remember { mutableStateOf("") }
        var target by remember { mutableStateOf("") }
        var result by remember { mutableStateOf("") }
        var initiatorType by remember { mutableStateOf("") }
        var activeFilters by remember { mutableStateOf(emptyMap<String, String>()) }
        var path by remember { mutableStateOf("") }
        var hotDays by remember { mutableStateOf("90") }
        var error by remember { mutableStateOf<String?>(null) }
        var busy by remember { mutableStateOf(false) }

        fun load(reset: Boolean) { scope.launch {
            busy = true; error = null
            val draftFilters = mapOf("from" to (period.utcBoundary(false) ?: period), "to" to (to.utcBoundary(true) ?: to), "category" to category, "initiator" to initiator, "initiatorType" to initiatorType, "target" to target, "result" to result)
            val filters = if (reset) draftFilters else activeFilters
            client.getEventJournal(cursor = if (reset) null else cursor, from = filters["from"], to = filters["to"],
                category = filters["category"], initiator = filters["initiator"], initiatorType = filters["initiatorType"], target = filters["target"], result = filters["result"])
                .onSuccess { page ->
                    if (reset) activeFilters = draftFilters
                    events = if (reset) page.events else events + page.events
                    cursor = page.nextCursor
                    archives = page.unavailableArchives
                }
                .onFailure { error = it.message ?: "Не удалось загрузить журнал" }
            busy = false
        } }
        LaunchedEffect(Unit) {
            load(true)
            client.getEventJournalSettings().onSuccess { settings = it; path = it.archivePath; hotDays = it.hotDays.toString() }
                .onFailure { error = it.message }
        }
        LaunchedEffect(settings?.running) {
            while (settings?.running == true) {
                kotlinx.coroutines.delay(2000)
                client.getEventJournalSettings().onSuccess { settings = it }
            }
        }
        Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Журнал событий", style = MaterialTheme.typography.headlineSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(period, { period = it }, label = { Text("С даты (ГГГГ-ММ-ДД)") }, modifier = Modifier.weight(1f), isError = period.isNotBlank() && period.utcBoundary(false) == null)
                OutlinedTextField(to, { to = it }, label = { Text("По дату (ГГГГ-ММ-ДД)") }, modifier = Modifier.weight(1f), isError = to.isNotBlank() && to.utcBoundary(true) == null)
                ChoiceField("Категория", category, { category = it }, mapOf("" to "Все", "user" to "Пользователи", "access" to "Доступ", "library" to "Библиотеки", "scan" to "Сканирование", "artwork" to "Обложки", "metadata" to "Метаданные", "settings" to "Настройки", "database" to "База данных", "system" to "Система"), Modifier.weight(1f))
                OutlinedTextField(initiator, { initiator = it }, label = { Text("Инициатор") }, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(target, { target = it }, label = { Text("Объект") }, modifier = Modifier.weight(1f))
                ChoiceField("Тип инициатора", initiatorType, { initiatorType = it }, mapOf("" to "Все", "USER" to "Пользователь", "AUTOMATIC" to "Автоматическое действие"), Modifier.weight(1f))
                ChoiceField("Результат", result, { result = it }, mapOf("" to "Все", "SUCCESS" to "Успешно", "FAILURE" to "Ошибка", "CANCELLED" to "Отменено"), Modifier.weight(1f))
                Button(onClick = {
                    val validDates = (period.isBlank() || period.utcBoundary(false) != null) && (to.isBlank() || to.utcBoundary(true) != null)
                    if (!validDates) error = "Введите дату в формате ГГГГ-ММ-ДД"
                    else if (period.isNotBlank() && to.isNotBlank() && period > to) error = "Начальная дата должна быть раньше конечной"
                    else load(true)
                }, enabled = !busy) { Text("Применить фильтры") }
            }
            archives.forEach { Text("Архив за $it недоступен", color = MaterialTheme.colorScheme.error) }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(events, key = { it.id }) { EventRow(it) }
                item { if (cursor != null) Button(onClick = { load(false) }, enabled = !busy) { Text("Загрузить ещё") } }
            }
            HorizontalDivider()
            Text("Архив журнала", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(path, { path = it }, label = { Text("Путь архива (пусто — по умолчанию)") }, modifier = Modifier.weight(2f))
                OutlinedTextField(hotDays, { hotDays = it.filter(Char::isDigit) }, label = { Text("Дней в активном журнале") }, modifier = Modifier.weight(1f))
                Button(onClick = { val days = hotDays.toIntOrNull(); if (days == null || days !in 1..3650) error = "Число дней должно быть от 1 до 3650" else scope.launch { client.updateEventJournalSettings(path, days).onSuccess { settings = it }.onFailure { error = it.message } } }) { Text("Сохранить") }
                Button(onClick = { scope.launch { client.archiveEventJournal().onSuccess { client.getEventJournalSettings().onSuccess { settings = it } }.onFailure { error = it.message } } }, enabled = settings?.running != true) { Text("Архивировать сейчас") }
            }
            settings?.let { Text("Путь: ${it.archivePath.ifBlank { it.defaultArchivePath }} · Последний запуск: ${it.lastRunAt ?: "нет"} · ${it.lastRunResult ?: "—"} ${it.lastRunMessage.orEmpty()}") }
        }
    }
}

@Composable private fun EventRow(event: EventJournalEntry) {
    var expanded by remember(event.id) { mutableStateOf(false) }
    ElevatedCard(Modifier.fillMaxWidth().clickable { expanded = !expanded }) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("${event.occurredAt} · ${label(event.category)} · ${label(event.action)} · ${outcome(event.result)}", style = MaterialTheme.typography.titleSmall)
            Text("Инициатор: ${if (event.initiatorType == "AUTOMATIC") "Автоматическое действие" else event.initiatorName ?: "Пользователь"}")
            Text("${label(event.targetType ?: "object")}: ${event.targetName ?: event.targetId ?: "—"}")
            event.summary?.let { Text(it) }
            if (expanded) {
                Text("ID события: ${event.id}")
                Text("ID инициатора: ${event.initiatorId ?: "—"} · Операция: ${event.operationId ?: "—"}")
                event.details.forEach { (key, value) -> Text("${label(key)}: $value", style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

@Composable private fun ChoiceField(title: String, value: String, onChange: (String) -> Unit, options: Map<String, String>, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier) {
        OutlinedTextField(options[value] ?: title, {}, label = { Text(title) }, readOnly = true, modifier = Modifier.fillMaxWidth().clickable { expanded = true })
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (key, text) -> DropdownMenuItem(text = { Text(text) }, onClick = { onChange(key); expanded = false }) }
        }
    }
}

private fun String.utcBoundary(end: Boolean): String? {
    if (isBlank()) return ""
    val date = runCatching { kotlinx.datetime.LocalDate.parse(this) }.getOrNull() ?: return null
    return if (end) "${date}T23:59:59.999999Z" else "${date}T00:00:00Z"
}

private fun outcome(value: String): String = when (value) {
    "SUCCESS" -> "Успешно"
    "FAILURE" -> "Ошибка"
    "CANCELLED" -> "Отменено"
    else -> value
}

private fun label(value: String): String = when (value.lowercase()) {
    "user" -> "Пользователи"; "access" -> "Доступ"; "library" -> "Библиотеки"
    "scan" -> "Сканирование"; "artwork" -> "Обложки"; "metadata" -> "Метаданные"
    "settings" -> "Настройки"; "database" -> "База данных"; "automatic" -> "Автоматическое действие"
    "created" -> "Создан"; "renamed" -> "Переименован"; "deleted" -> "Удалён"
    "role_changed" -> "Роль изменена"; "enabled_changed" -> "Доступность изменена"
    "password_reset" -> "Пароль сброшен администратором"; "email_changed" -> "Адрес эл. почты изменён"
    "password_changed" -> "Пароль изменён"
    "user_libraries_changed" -> "Доступ к библиотекам изменён"; "updated" -> "Обновлено"
    "started" -> "Запущено"; "automatic_started" -> "Автоматическое сканирование запущено"
    "completed" -> "Завершено"; "automatic_completed" -> "Автоматическое сканирование завершено"
    "failed" -> "Завершилось с ошибкой"; "automatic_failed" -> "Автоматическое сканирование завершилось с ошибкой"
    "cancelled" -> "Отменено"; "directory_updated" -> "Обложка папки обновлена"
    "track_embedded" -> "Обложка трека встроена"; "track_embed_failed" -> "Не удалось встроить обложку трека"
    "tags_updated" -> "Теги трека обновлены"; "tags_update_failed" -> "Не удалось обновить теги трека"
    "general_updated" -> "Общие настройки обновлены"; "transcoding_updated" -> "Настройки транскодирования обновлены"
    "advanced_updated" -> "Расширенные настройки обновлены"; "music_folders_updated" -> "Настройки папок обновлены"
    "music_folders_expunged" -> "Неиспользуемые папки очищены"; "settings_updated" -> "Параметры подключения обновлены"
    "backup" -> "Резервная копия"; "export" -> "Экспорт базы данных"; "import_started" -> "Импорт базы данных запущен"
    "import" -> "Импорт базы данных"; "account_created" -> "Создана учётная запись"; "password_recovered" -> "Пароль восстановлен"
    "database_backup" -> "Создана резервная копия по расписанию"
    "file_uploaded" -> "Файл загружен"
    "event_journal_archive" -> "Архив журнала событий создан"
    "event_journal_settings_changed" -> "Настройки журнала событий изменены"
    "event_journal_archive_settings_updated" -> "Настройки архива журнала изменены"
    "system" -> "Система"
    else -> value
}

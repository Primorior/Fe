# Fe — the simple economy plugin (fork)

Fork of [Fe by niccholaspage](https://github.com/niccholaspage/Fe), updated for
**Paper 26.3** (Java 25) with Adventure/MiniMessage instead of the deprecated
`ChatColor` API. Runs on **Spigot too**: Adventure is bundled (shaded) into the
jar, and all chat output is sent as legacy strings.

## Building

Requires JDK 25 and Maven:

```bash
mvn package
```

The jar lands in `target/Fe_v<version>.jar`. The Paper API version is set via
the `paper.version` property in `pom.xml`.

## Configuration

All settings live in `plugins/Fe/config.yml`. Highlights:

| Setting | Default | Description |
|---|---|---|
| `settings.language` | `en` | Language of all messages (see below) |
| `settings.debug` | `false` | Logs a stacktrace on every economy API call |
| `settings.new-player-holdings` | `10.00` | Starting balance |
| `settings.maximum-holdings` | `-1.0` | Balance cap, `-1` = unlimited |
| `settings.autoclean` | `true` | Removes default-balance accounts on startup |
| `settings.database-type` | `sqlite` | `sqlite` or `mysql` |

## Languages

Messages can be translated without touching code:

1. **Choose a language** — set `settings.language` in `config.yml`.
   Bundled: `en` (English, default) and `de` (German).
2. **Custom languages** — drop a YAML file named after the language into
   `plugins/Fe/lang/` (e.g. `fr.yml`, structured like `lang/en.yml`) and set
   `settings.language: fr`. The bundled files are extracted to that folder on
   first start, so they can be edited in place; a file in `plugins/Fe/lang/`
   takes precedence over the one bundled in the jar.
3. **Per-message overrides** — `plugins/Fe/phrases.yml` overrides individual
   messages of any loaded language.

Messages support [MiniMessage](https://docs.advntr.dev/minimessage/format.html)
tags (`<gold>`, `<gray>`, …); `$1`, `$2`, `$3` are placeholders.

## Vault

If Vault is installed, Fe registers itself as economy provider automatically.

## Changes in this fork

- Updated to Paper 26.3 API / Java 25; chat output migrated to
  Adventure/MiniMessage (`ChatColor` removed)
- Spigot support: Adventure 5.x is shaded into the jar under a relocated
  package (`com.niccholaspage.Fe.libs.kyori`), components are sent as
  legacy strings so no Paper-only API is required at runtime
- Language system (`settings.language` + `lang/*.yml`)
- Autoclean now also clears the in-memory account cache
- `/fe reload` no longer leaves stale database instances behind
- SQL errors are logged with context instead of being swallowed
- Database access is synchronized against the connection-keepalive task
- Money rounding uses a fixed locale (no more crashes on non-English servers)
- Vault integration fixes (plugin-name lookup, plain-text `format`)

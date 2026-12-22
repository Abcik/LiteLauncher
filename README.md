<img width="880" height="660" alt="LiteLauncher 1.0" src="docs/screenshot.png" />


# LiteLauncher

LiteLauncher is a lightweight launcher for Minecraft: Java Edition, focused on a clean interface and straightforward version, profile, instance, loader, and modpack management.

Official website: https://litelauncher.net

Discord: https://discord.com/invite/DJ2YYnS8YV


## Repository

- `Launcher/` — the main LiteLauncher client.
- `Bootstrap/` — bootstrap/update launcher.
- `Installers/` — current Windows, Linux, and macOS installer sources.

The launcher is developed for **Java 25**. Official installers download and manage the required Java runtime automatically.

## Themes

LiteLauncher comes with four themes: the standard one, Sunset, Sakura, and Ocean. Each has a light and a dark mode. Open **Settings → Themes** to choose a theme or to change its colors; changing a built-in theme creates your own copy.

To add a theme, drop its `.json` file onto the list of themes:

```json
{
  "title": "Sakura",
  "subtitle": "Soft pink",
  "light": {
    "ACCENT_GLARE": "#FF9ABB",
    "ACCENT": "#D8719C",
    "ACCENT_SHADOW": "#A74D7D"
  },
  "dark": {
    "ACCENT_GLARE": "#FF9ABB",
    "ACCENT": "#D8719C",
    "ACCENT_SHADOW": "#A74D7D"
  }
}
```

Only `title` is required. Colors that are not listed stay standard; the theme editor shows the names of all of them.

## Source availability

The complete LiteLauncher client source is publicly available for transparency, review, local development, and contributions.

LiteLauncher is **source-available**. The license permits viewing, auditing, local modification, local builds, and GitHub forks for development/contribution purposes, but does **not** permit distributing modified builds, derivative launchers, or other public distributions without permission.

See [LICENSE](LICENSE) for the exact terms.

Third-party code remains under its own license. In particular, the bundled nanojson sources are licensed under Apache-2.0; see `LICENSES/Apache-2.0.txt`.


## ❤️ Support LiteLauncher

LiteLauncher is developed and maintained independently.

If you enjoy the project and would like to support its continued development, you can do so on Ko-fi. Contributions help cover development costs and give me more time to work on new features, fixes, and improvements.

<a href="https://ko-fi.com/abcik">
  <img src="https://ko-fi.com/img/githubbutton_sm.svg" alt="Support LiteLauncher on Ko-fi">
</a>

Support is completely optional — using LiteLauncher will always remain free.

## Contributing

Pull requests and bug reports are welcome. By submitting a contribution, you agree to the contribution terms in Section 7 of the LiteLauncher Source Available License 1.0.

## Disclaimer

LiteLauncher is an independent project and is not affiliated with, endorsed by, or sponsored by Mojang Studios or Microsoft.

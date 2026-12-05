# Tasy

Tasy is an Android music-discovery and lyrics player with an Apple Music-inspired dark, album-art-forward interface. It searches YouTube's official Data API, plays results using YouTube's official embedded IFrame player, and highlights timestamped lyrics from LRCLIB in step with the embedded player's position.

## Build and run

1. Install Android Studio (or Android SDK + JDK 17) and open this repository.
2. In Google Cloud Console, create a project, enable **YouTube Data API v3**, and create an API key. Restrict the key to the YouTube Data API and, for production, to your Android app.
3. Add a `local.properties` file at the repository root (do not commit it):

   ```properties
   sdk.dir=/path/to/your/Android/Sdk
   YOUTUBE_API_KEY=your_api_key_here
   ```

   Android Studio normally creates `local.properties` with `sdk.dir`; add the API key as another line.
4. Sync Gradle and run the `app` configuration on an Android device or emulator with internet access.

Search requires the API key. The app does not bundle a key or collect Google credentials. The **Open YouTube Music** button opens the official YouTube Music website/app, where the user can sign in. Public videos play in YouTube's official embedded player; availability, ads, age restrictions, and playback behavior are controlled by YouTube.

## Lyrics and artwork

Artwork comes from the YouTube search result thumbnails. Tasy requests synced, line-timestamped lyrics from LRCLIB and highlights the current line using the embedded player's playback time. Lyrics are best-effort: availability and accuracy depend on LRCLIB, and most synced-LRC sources provide line-level rather than word-by-word timestamps. Tasy does not invent missing lyrics. No image files are required; all artwork is loaded from the API response.

## Notes

- This is an independent app and is not affiliated with Apple, Google, YouTube, or LRCLIB.
- YouTube API quota and terms apply. Playback requires network access and a supported YouTube embed; some videos cannot be embedded.
- The YouTube Data API does not provide YouTube Music subscription playback, a private music library, or an in-app Google sign-in API. Tasy uses the public official player rather than scraping private endpoints or extracting media streams. Background playback and paid YouTube Music features are not provided.
- Keep `local.properties` and API keys out of version control. For a public release, use a secured backend or a managed key strategy rather than shipping an unrestricted key in an APK.

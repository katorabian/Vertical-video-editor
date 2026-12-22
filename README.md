<p align="center">
  <img src="docs/icon.png" width="88" alt="Vertical Video Editor icon">
</p>

<h1 align="center">Vertical Video Editor</h1>

<p align="center">
  A portrait story editor for Android: shoot or pick a clip, drop text and stickers on top, then save or export the result.
</p>

<p align="center">
  <img src="docs/demo/edit-photo.gif" width="240" alt="Opening a photo from the library and adding text">
  &nbsp;&nbsp;
  <img src="docs/demo/text-story.gif" width="240" alt="Creating a text story and switching the background">
</p>

Vertical Video Editor is a standalone sample around two library modules. `:editor` owns the camera, gallery, and story screens. `:photoeditor` is the canvas that holds the photo or video plus movable text and stickers. `:app` is a thin host that wires navigation and saves the finished file to the gallery.

The flow is deliberately small: **Photo**, **Text**, or **Video** on the camera screen, then the same editor chrome for every story type — text, stickers, undo/redo, Save, and Export.

## Screenshots

<p align="center">
  <img src="docs/screenshots/01_camera.png" width="180" alt="Photo camera">
  <img src="docs/screenshots/03_text_mode.png" width="180" alt="Text story start">
  <img src="docs/screenshots/02_video_mode.png" width="180" alt="Video camera">
  <img src="docs/screenshots/05_gallery.png" width="180" alt="Library picker">
</p>

<p align="center">
  <img src="docs/screenshots/06_photo_editor.png" width="180" alt="Photo story editor">
  <img src="docs/screenshots/04_text_editor.png" width="180" alt="Text story editor">
  <img src="docs/screenshots/07_video_editor.png" width="180" alt="Video story editor">
</p>

## What you can do

- Capture a photo or a short vertical video with CameraX
- Start a text-only story on a gradient background
- Pick media from the device library and filter by folder
- Add text, change font, color, alignment, and background
- Place location, mention, and hashtag stickers
- Mute video audio, undo/redo edits, then Save or Export

## Modules

| Module | Role |
| --- | --- |
| `:app` | Sample application, Koin setup, navigation host |
| `:editor` | Camera, library, story editors, stickers, export |
| `:photoeditor` | Drawing canvas for photo, video, text, and stickers |

`:photoeditor` is a vendored and extended copy of [Burhanuddin Rashid's PhotoEditor](https://github.com/burhanrashid52/PhotoEditor) (MIT). The upstream library draws on a still image; this copy also hosts video stickers and the story overlays used by `:editor`.

## Stack

| Piece | Why it is here |
| --- | --- |
| Kotlin, Android Views, View Binding | UI |
| CameraX | Photo and video capture |
| Navigation Component | Camera → library → editor graph |
| Koin | Host wiring for navigation and media queries |
| Glide | Thumbnails and image loading |
| Material Components, Flexbox | Chrome and sticker picker |
| [PhotoEditor](https://github.com/burhanrashid52/PhotoEditor) by Burhanuddin Rashid | Canvas, MIT |
| [RxFFmpeg](https://github.com/microshow/RxFFmpeg) by microshow | Story export pipeline; the artifact packages FFmpeg |
| [BaseRecyclerViewAdapterHelper](https://github.com/CymChad/BaseRecyclerViewAdapterHelper) by CymChad | Gallery and picker lists, MIT |
| Gson, AndroidX ExifInterface | Metadata and photo orientation |

AndroidX, CameraX, Material, Navigation, Flexbox, and Gson keep their upstream licenses. RxFFmpeg is consumed from JitPack; FFmpeg itself is LGPL/GPL depending on the build that the artifact ships.

## Run the sample

Requirements: Android Studio with JDK 17+, Android SDK 35, a device or emulator on API 26+.

```bash
git clone https://github.com/katorabian/Vertical-video-editor.git
cd Vertical-video-editor
```

Open the project in Android Studio and run the `app` configuration. From a terminal:

```bash
./gradlew :app:installDebug
```

On Windows:

```bat
gradlew.bat :app:installDebug
```

Grant camera, microphone, and media permissions when the app asks. The camera screen is the start destination.

## Use it in another app

The sample host is the reference integration. `:editor` talks to the host through `StoryCreatorNav`, `QueryFiles`, and `GetBuildConfig`. A host activity should also implement `AppBarController` and register for the export broadcast.

1. Include the modules:

```kotlin
include(":editor")
include(":photoeditor")
```

```kotlin
dependencies {
    implementation(project(":editor"))
    implementation(project(":photoeditor"))
}
```

2. Start Koin the same way as `EditorApp`, providing `StoryCreatorNav` and `QueryFiles`.

3. Host the graph from `editor_graph.xml` with `cameraFragment` as the start destination.

4. Implement navigation, for example opening the photo editor:

```kotlin
override fun cameraFragmentToImageStoryEditor(
    fragment: Fragment,
    mediaContent: PhotoMedia
) {
    fragment.safeNavigate(
        R.id.imageStoryEditorFragment,
        Bundle().apply { putString("imageUri", mediaContent.uri.toString()) }
    )
}
```

5. Listen for the finished file. The sample does this in `MainActivity` and writes the result into MediaStore:

```kotlin
val path = intent.getStringExtra(PARAM_RESULT)
val cover = intent.getStringExtra(PARAM_COVER_RESULT)
```

`StoryCreatorNavImpl` in `:app` is the full navigation map if you want to copy the sample instead of writing a new host.

## Permissions

The sample asks for camera, microphone, media/storage, notifications, and location. Location is only used when a location sticker is added.

## Notes

- Portrait only
- `minSdk` 26, `targetSdk` 35
- Export of a composed story goes through the FFmpeg service in `:editor`
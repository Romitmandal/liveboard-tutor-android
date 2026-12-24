# Keep NanoHTTPD internals intact for release shrinking
-keep class fi.iki.elonen.** { *; }
-dontwarn fi.iki.elonen.**

# Keep AndroidManifest components cleanly
-keep class com.romit.liveboardtutor.LiveBoardApp { *; }
-keep class com.romit.liveboardtutor.MainActivity { *; }
-keep class com.romit.liveboardtutor.server.BridgeService { *; }

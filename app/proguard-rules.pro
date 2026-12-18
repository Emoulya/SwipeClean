# Keep rules minimal untuk CleanSwipe (R8 Full Mode / AGP 9.4+)

# Custom Views yang di-inflate dari XML (res/layout/view_video_player.xml)
-keep public class androidx.media3.ui.PlayerView {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}

# Pertahankan nama baris & nama file sumber untuk analisis crash report
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

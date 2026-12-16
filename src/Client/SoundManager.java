package Client;

import javax.sound.sampled.*;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// 한 클라이언트에서 배경음악을 한 곡만 재생한다. 오디오 로딩은 화면 스레드 밖에서 수행한다.
public final class SoundManager {
    private static final ExecutorService audio = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "game-audio"); t.setDaemon(true); return t;
    });
    private static Clip clip;
    private static String current;
    private SoundManager() {}

    public static void play(String name) {
        audio.execute(() -> {
            if (name.equals(current) && clip != null && clip.isRunning()) return;
            close();
            try {
                URL url = SoundManager.class.getResource("/assets/" + name);
                if (url == null) throw new IllegalArgumentException("음악 파일 없음: " + name);
                try (AudioInputStream stream = AudioSystem.getAudioInputStream(url)) {
                    clip = AudioSystem.getClip();
                    clip.open(stream);
                }
                current = name;
                clip.loop(Clip.LOOP_CONTINUOUSLY);
            } catch (Exception e) {
                close();
                System.err.println("배경음악 재생 실패: " + e.getMessage());
            }
        });
    }

    // 다른 화면에서 이미 음악을 바꿨다면 새 음악은 정지하지 않는다.
    public static void stop(String name) {
        audio.execute(() -> { if (name.equals(current)) close(); });
    }
    private static void close() {
        if (clip != null) { clip.stop(); clip.close(); clip = null; }
        current = null;
    }
}

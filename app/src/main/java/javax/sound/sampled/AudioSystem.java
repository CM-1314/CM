package javax.sound.sampled;

/**
 * Android 上没有 javax.sound.sampled，jump3r 的 LameEncoder 只用到 NOT_SPECIFIED 这个常量，
 * 这里做一个等价替身，和 {@link AudioFormat} 一起保证 MP3 编码在手机上跑得起来。
 */
public class AudioSystem {

    /** 表示「未指定」的取值，与 JDK 保持一致。 */
    public static final int NOT_SPECIFIED = -1;
}

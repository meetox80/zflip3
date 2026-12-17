package dev.kotwicha.zflip3.plugin;

public interface CoverBrightness {
    float level();

    void set(float level, boolean done);

    void close();
}

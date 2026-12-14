# tools/

本目录**不参与构建**，是排查环境问题时留下的辅助脚本与临时 classpath。

## `tools/libs/`

手工 `javac` 验证用的软链（指向 Gradle 缓存里的反混淆产物）。
它们只是符号链接，不占空间，也不进 jar。删掉不影响 `gradlew build`。

用途：在 Gradle 因网络问题跑不通时，直接用 `javac` 验证源码能否编译：

```bash
CP=$(ls tools/libs/*.jar | tr '\n' ':')
/root/jdk/bin/javac -encoding UTF-8 -source 21 -target 21 -cp "$CP" \
  -d /tmp/outcls $(find src/main/java -name '*.java')
```

需要重建软链时（路径按本机缓存实际情况调整）：

```bash
ln -s <neoform 的 compiledWithNeoForge_*_output.jar>  tools/libs/minecraft-neoforge-1.21.1-merged.jar
ln -s <lwjgl-3.3.3.jar>                              tools/libs/
ln -s <lwjgl-opengl-3.3.3.jar>                       tools/libs/
ln -s <log4j-api-2.22.1.jar>                         tools/libs/
ln -s <bus-8.0.5.jar>                                tools/libs/
ln -s <loader-4.0.42.jar>                            tools/libs/
```

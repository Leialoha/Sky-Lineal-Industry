package dev.leialoha.mods.sli.client.render;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.shaderc.Shaderc;
import org.lwjgl.util.shaderc.ShadercIncludeResolve;
import org.lwjgl.util.shaderc.ShadercIncludeResult;
import org.lwjgl.util.shaderc.ShadercIncludeResultRelease;

class ShaderCompileTest {
    private static final int TARGET_ENV_VULKAN = 0;
    private static final int TARGET_ENV_VERSION = 4202496;
    private static final String ZERO_TO_ONE = "RENDERPEARL_DEPTH_IS_ZERO_TO_ONE";
    //? if >=26.4 {
    /*private static final Map<String, String> OIT = Map.of(
            "OIT", "", "OIT_NUMBER_OF_DEPTH_BINS", "8", "OIT_TRANSMITTANCE_TARGET_COUNT", "2");
    *///?} else {
    private static final Map<String, String> OIT = Map.of(
            "OIT", "", "OIT_WAVELET_RANK", "2", "OIT_COEFF_COUNT", "8", "OIT_COEFF_ATTACHMENT_COUNT", "2");
    //?}
    private static final List<Variant> VARIANTS = List.of(
            new Variant("plain", Map.of()),
            new Variant("oit depth bounds", with(OIT, "OIT_ALPHA_ONLY", "OIT_DEPTH_BOUNDS")),
            new Variant("oit transmittance", with(OIT, "OIT_ALPHA_ONLY", "OIT_TRANSMITTANCE")),
            new Variant("oit accumulate", with(OIT, "OIT_ACCUMULATE")));

    private static ZipFile minecraft;
    private static Path assets;
    private static long compiler;

    @BeforeAll
    static void open() throws IOException {
        minecraft = new ZipFile(System.getProperty("sli.minecraftJar"));
        assets = Path.of(System.getProperty("sli.shaderRoot"));
        compiler = Shaderc.shaderc_compiler_initialize();
        assertTrue(compiler != 0L, "shaderc failed to initialize");
    }

    @AfterAll
    static void close() throws IOException {
        Shaderc.shaderc_compiler_release(compiler);
        minecraft.close();
    }

    @TestFactory
    Stream<DynamicTest> modShadersCompile() throws IOException {
        List<Path> shaders = new ArrayList<>();
        try (Stream<Path> files = Files.walk(assets)) {
            files.filter(path -> path.getParent().endsWith(Path.of("shaders", "core")))
                    .filter(path -> path.toString().endsWith(".vsh") || path.toString().endsWith(".fsh"))
                    .forEach(shaders::add);
        }
        assertFalse(shaders.isEmpty(), "no mod shaders found under " + assets);
        return shaders.stream().flatMap(path -> VARIANTS.stream().flatMap(variant -> Stream.of(false, true).map(zeroToOne ->
                DynamicTest.dynamicTest(
                        assets.relativize(path) + " [" + variant.name() + (zeroToOne ? ", zero-to-one depth]" : ", negative-one-to-one depth]"),
                        () -> compile(path, variant, zeroToOne)))));
    }

    private static Map<String, String> with(Map<String, String> base, String... flags) {
        Map<String, String> defines = new LinkedHashMap<>(base);
        for (String flag : flags) {
            defines.put(flag, "");
        }
        return defines;
    }

    private static void compile(Path path, Variant variant, boolean zeroToOne) throws IOException {
        String source = Files.readString(path, StandardCharsets.UTF_8);
        int kind = path.toString().endsWith(".fsh") ? Shaderc.shaderc_glsl_fragment_shader : Shaderc.shaderc_glsl_vertex_shader;
        long options = Shaderc.shaderc_compile_options_initialize();
        ByteBuffer sourceBuffer = MemoryUtil.memUTF8(source, false);
        ByteBuffer nameBuffer = MemoryUtil.memUTF8(path.getFileName().toString());
        ByteBuffer entryBuffer = MemoryUtil.memUTF8("main");
        List<Long> includes = new ArrayList<>();
        try (ShadercIncludeResolve resolve = ShadercIncludeResolve.create((user, requested, type, requesting, depth) -> {
                 long result = include(MemoryUtil.memUTF8(requested));
                 includes.add(result);
                 return result;
             });
             ShadercIncludeResultRelease release = ShadercIncludeResultRelease.create((user, result) -> { })) {
            Shaderc.shaderc_compile_options_set_target_env(options, TARGET_ENV_VULKAN, TARGET_ENV_VERSION);
            Shaderc.shaderc_compile_options_set_auto_bind_uniforms(options, true);
            Shaderc.shaderc_compile_options_set_preserve_bindings(options, false);
            if (zeroToOne) {
                Shaderc.shaderc_compile_options_add_macro_definition(options, ZERO_TO_ONE, "");
            }
            variant.defines().forEach((name, value) -> Shaderc.shaderc_compile_options_add_macro_definition(options, name, value));
            Shaderc.shaderc_compile_options_set_include_callbacks(options, resolve, release, 0L);
            long result = Shaderc.shaderc_compile_into_spv(compiler, sourceBuffer, kind, nameBuffer, entryBuffer, options);
            try {
                if (Shaderc.shaderc_result_get_compilation_status(result) != Shaderc.shaderc_compilation_status_success) {
                    fail(path.getFileName() + " [" + variant.name() + "] failed to compile:\n" + Shaderc.shaderc_result_get_error_message(result));
                }
            } finally {
                Shaderc.shaderc_result_release(result);
            }
        } finally {
            Shaderc.shaderc_compile_options_release(options);
            MemoryUtil.memFree(sourceBuffer);
            MemoryUtil.memFree(nameBuffer);
            MemoryUtil.memFree(entryBuffer);
            for (long result : includes) {
                ShadercIncludeResult include = ShadercIncludeResult.create(result);
                MemoryUtil.memFree(include.source_name());
                MemoryUtil.memFree(include.content());
                include.free();
            }
        }
    }

    private record Variant(String name, Map<String, String> defines) {
    }

    private static long include(String requested) {
        int colon = requested.indexOf(':');
        String namespace = colon < 0 ? "minecraft" : requested.substring(0, colon);
        String file = colon < 0 ? requested : requested.substring(colon + 1);
        String relative = namespace + "/shaders/include/" + file;
        Optional<String> content = readInclude(relative);
        ShadercIncludeResult result = ShadercIncludeResult.calloc();
        result.source_name(MemoryUtil.memUTF8(content.isPresent() ? requested : "", false));
        result.content(MemoryUtil.memUTF8(content.orElse("include not found: " + relative), false));
        return result.address();
    }

    private static Optional<String> readInclude(String relative) {
        try {
            Path local = assets.resolve(relative);
            if (Files.isRegularFile(local)) {
                return Optional.of(Files.readString(local, StandardCharsets.UTF_8));
            }
            ZipEntry entry = minecraft.getEntry("assets/" + relative);
            if (entry == null) {
                return Optional.empty();
            }
            return Optional.of(new String(minecraft.getInputStream(entry).readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }
}

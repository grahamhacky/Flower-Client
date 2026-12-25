add_rules("mode.release")
add_repositories("levimc-repo https://github.com/LiteLDev/xmake-repo.git")

-- LeviBuildScript's rules read this.
option("target_type")
    set_default("client")
    set_showmenu(true)
    set_values("client")
option_end()

-- The same versions LeviLamina 26.60.14 was built with. sdk/ (its headers and an import library made from the
-- released LeviLamina.dll) is put there by .github/workflows/nightshade-bedrock.yml.
add_requires("entt v4.0.0", "expected-lite v0.8.0", "fmt 11.2.0", "gsl v4.2.0", "glm 1.0.1", "leveldb 1.23", "magic_enum v0.9.7",
    "nlohmann_json v3.12.0", "rapidjson 2025.02.05", "type_safe v0.2.4", "pcg_cpp v1.0.0", "pfr 2.1.1", "symbolprovider v1.3.0",
    "parallel-hashmap v2.0.0", "concurrentqueue v1.0.4", "stb 2025.03.14", "bedrockdata v26.60.5-client.22", "levibuildscript 0.6.1")

set_runtimes("MD")

target("Nightshade")
    add_rules("@levibuildscript/linkrule")
    add_rules("@levibuildscript/modpacker", {modVersion = "1.0.0"})
    set_kind("shared")
    set_languages("c++20")
    set_toolchains("clang-cl")
    set_exceptions("none") -- /EHa below
    add_defines("LL_PLAT_C", "NOMINMAX", "UNICODE", "WIN32_LEAN_AND_MEAN", "_HAS_CXX23=1", "ENTT_PACKED_PAGE=128", "ENTT_SPARSE_PAGE=4096", "ENTT_NO_MIXIN")
    add_cxflags("/EHa", "/EHs", "/utf-8", "/W3", "-Wno-microsoft-cast", "-Wno-invalid-offsetof", "-Wno-c++2b-extensions", "-Wno-microsoft-include",
        "-Wno-overloaded-virtual", "-Wno-ignored-qualifiers", "-Wno-missing-field-initializers", "-Wno-potentially-evaluated-expression",
        "-Wno-pragma-system-header-outside-header", "-Werror=deprecated-declarations", {force = true})
    add_packages("entt", "expected-lite", "fmt", "gsl", "glm", "leveldb", "magic_enum", "nlohmann_json", "rapidjson", "type_safe", "pcg_cpp", "pfr",
        "symbolprovider", "parallel-hashmap", "concurrentqueue", "stb", "bedrockdata")
    for _, root in ipairs({"common/common", "common/windows", "client/common", "client/windows"}) do
        add_includedirs("sdk/include/" .. root, {external = true})
    end
    add_linkdirs("sdk/lib")
    add_links("LeviLamina")
    add_syslinks("user32")
    add_includedirs("src")
    add_files("src/**.cpp")

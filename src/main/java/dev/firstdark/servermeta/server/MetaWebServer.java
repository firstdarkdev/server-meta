package dev.firstdark.servermeta.server;

import dev.firstdark.servermeta.MetaServer;
import dev.firstdark.servermeta.database.DatabaseController;
import dev.firstdark.servermeta.database.IVersionTable;
import dev.firstdark.servermeta.database.tables.*;
import dev.firstdark.servermeta.models.api.MetaResponse;
import dev.firstdark.servermeta.models.api.VersionResponse;
import dev.firstdark.servermeta.utils.MinecraftVersionConverter;
import dev.firstdark.servermeta.utils.MinecraftVersionResolver;
import dev.firstdark.servermeta.readers.FabricMetaReader;
import dev.firstdark.servermeta.readers.QuiltMetaReader;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.Header;
import io.javalin.plugin.bundled.CorsPluginConfig;
import lombok.Getter;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

import java.util.*;

import static io.javalin.apibuilder.ApiBuilder.get;
import static io.javalin.apibuilder.ApiBuilder.path;

/**
 * @author HypherionSA
 * Main API logic
 */
public class MetaWebServer {

    public static final MetaWebServer INSTANCE = new MetaWebServer();

    private final HashMap<String, Class<?>> routes = new LinkedHashMap<>() {{
        put("fabric", FabricVersionsTable.class);
        put("forge", ForgeVersionsTable.class);
        put("quilt", QuiltVersionsTable.class);
        put("vanilla", MinecraftVersionsTable.class);
        put("paper", PaperVersionsTable.class);
        put("neoforge", NeoForgeVersionsTable.class);
    }};

    @Getter
    private final Javalin javalin;

    protected MetaWebServer() {
        javalin = Javalin.create(c -> c.plugins.enableCors(cors -> cors.add(CorsPluginConfig::anyHost)));
        javalin.before(ctx -> ctx.header(Header.ACCESS_CONTROL_ALLOW_ORIGIN, "*").header(Header.ACCESS_CONTROL_ALLOW_HEADERS, "Origin, X-Requested-With, Content-Type, Accept"));
        javalin.routes(() -> path("v1/{platform}", () -> {
            get("/", this::getAllVersions);
            get("/meta", this::getMeta);
            get("/minecraft", this::getMinecraftVersions);
            get("/minecraft/{minecraftVersion}", this::getVersionsForMinecraft);
            get("/{version}", this::getVersion);
        }));
    }

    private void getMeta(Context context) {
        String platform = context.pathParam("platform");
        Class<?> t = routes.get(platform);
        if (t == null) {
            context.status(404);
            return;
        }
        HashMap<String, List<String>> returnVersions = new HashMap<>();

        try {
            if (isLoaderPlatform(platform)) {
                List<String> loaders = getLoaderVersions(t);
                List<String> gameVersions = loaders.isEmpty() ? List.of() : getSupportedMinecraftVersions(platform).stream().map(MinecraftVersionsTable::getVersion).toList();

                for (String version : gameVersions)
                    returnVersions.put(version, loaders);

                context.json(new MetaResponse(gameVersions, returnVersions));
                return;
            }

            List<IVersionTable> results = (List<IVersionTable>) DatabaseController.INSTANCE.getDB().getCollection(t);

            for (IVersionTable res : results) {
                String version = res.toVersionResponse().getVersion();
                if (!platform.equalsIgnoreCase("vanilla")) {
                    if (version.contains("+")) {
                        version = version.split("\\+")[0];
                    }

                    if (version.contains("-")) {
                        version = version.split("-")[0];
                    }
                }

                returnVersions.computeIfAbsent(version, k -> new ArrayList<>()).add(res.toVersionResponse().getVersion().replace(version + "+", "").replace(version + "-", ""));
            }

            List<String> sortedGameVersions = new ArrayList<>(returnVersions.keySet().stream().sorted(Comparator.comparing(MinecraftVersionConverter::parse)).toList());
            Collections.reverse(sortedGameVersions);

            context.json(new MetaResponse(sortedGameVersions, returnVersions));
            return;
        } catch (Exception ignored) {
            ignored.printStackTrace();
        }

        context.status(404);
    }

    private void getVersion(Context context) {
        String platform = context.pathParam("platform");
        Class<?> t = routes.get(platform);
        if (t == null) {
            context.status(404);
            return;
        }

        try {
            String versionId = context.pathParam("version");

            if (isLoaderPlatform(platform)) {
                int separator = versionId.indexOf('+');
                if (separator <= 0 || separator == versionId.length() - 1) {
                    context.status(404);
                    return;
                }

                String gameVersion = versionId.substring(0, separator);
                String loaderVersion = versionId.substring(separator + 1);
                MinecraftVersionsTable minecraft = DatabaseController.INSTANCE.getDB().findById(gameVersion, MinecraftVersionsTable.class);

                if (minecraft == null || !isSupportedMinecraftVersion(platform, gameVersion) || DatabaseController.INSTANCE.getDB().findById(loaderVersion, t) == null) {
                    context.status(404);
                    return;
                }

                context.json(createLoaderResponse(platform, minecraft, loaderVersion));
                return;
            }

            IVersionTable result = (IVersionTable) DatabaseController.INSTANCE.getDB().findById(versionId, t);
            if (result != null) {
                context.json(createStoredResponse(platform, result));
                return;
            }
        } catch (Exception ignored) {}

        context.status(404);
    }

    private void getAllVersions(Context context) {
        String platform = context.pathParam("platform");
        Class<?> t = routes.get(platform);
        if (t == null) {
            context.status(404);
            return;
        }

        if (isLoaderPlatform(platform)) {
            List<MinecraftVersionsTable> minecraft = getSupportedMinecraftVersions(platform);
            List<String> loaders = getLoaderVersions(t);

            context.json(new AbstractList<VersionResponse>() {
                @Override
                public VersionResponse get(int index) {
                    Objects.checkIndex(index, size());
                    return createLoaderResponse(platform, minecraft.get(index / loaders.size()), loaders.get(index % loaders.size()));
                }

                @Override
                public int size() {
                    return Math.multiplyExact(minecraft.size(), loaders.size());
                }
            });

            return;
        }

        context.json(getStoredVersions(platform, t, null));
    }

    private void getVersionsForMinecraft(Context context) {
        String platform = context.pathParam("platform");
        String minecraftVersion = context.pathParam("minecraftVersion");
        Class<?> t = routes.get(platform);

        if (t == null) {
            context.status(404);
            return;
        }

        if (isLoaderPlatform(platform) || platform.equals("vanilla")) {
            MinecraftVersionsTable minecraft = DatabaseController.INSTANCE.getDB().findById(minecraftVersion, MinecraftVersionsTable.class);

            if (minecraft == null || (isLoaderPlatform(platform) && !isSupportedMinecraftVersion(platform, minecraftVersion))) {
                context.json(List.of());
                return;
            }

            if (platform.equals("vanilla")) {
                context.json(List.of(createStoredResponse(platform, minecraft)));
                return;
            }

            context.json(getLoaderVersions(t).stream()
                    .map(loader -> createLoaderResponse(platform, minecraft, loader))
                    .toList());
            return;
        }

        context.json(getStoredVersions(platform, t, minecraftVersion));
    }

    private void getMinecraftVersions(Context context) {
        String platform = context.pathParam("platform");
        Class<?> table = routes.get(platform);

        if (table == null) {
            context.status(404);
            return;
        }

        if (platform.equals("vanilla")) {
            context.json(getStoredVersions(platform, table, null));
            return;
        }

        if (isLoaderPlatform(platform)) {
            if (getLoaderVersions(table).isEmpty()) {
                context.json(List.of());
                return;
            }

            context.json(getSupportedMinecraftVersions(platform).stream()
                    .map(minecraft -> createStoredResponse("vanilla", minecraft))
                    .toList());
            return;
        }

        Map<String, VersionResponse> versions = new HashMap<>();

        for (Object row : DatabaseController.INSTANCE.getDB().getCollection(table)) {
            VersionResponse response = createStoredResponse(platform, (IVersionTable) row);
            String minecraftVersion = response.getMinecraftVersion();

            if (minecraftVersion == null || versions.containsKey(minecraftVersion))
                continue;

            MinecraftVersionsTable minecraft = DatabaseController.INSTANCE.getDB().findById(minecraftVersion, MinecraftVersionsTable.class);
            versions.put(minecraftVersion, minecraft == null
                    ? new VersionResponse(minecraftVersion, "", "", response.getType(), 0L, minecraftVersion)
                    : createStoredResponse("vanilla", minecraft));
        }

        context.json(versions.values().stream().sorted(Comparator.comparing((VersionResponse version) -> MinecraftVersionConverter.parse(version.getVersion())).reversed()).toList());
    }

    private List<VersionResponse> getStoredVersions(String platform, Class<?> table, String minecraftVersion) {
        List<VersionResponse> responses = new ArrayList<>(DatabaseController.INSTANCE.getDB().getCollection(table).stream()
                .map(entry -> createStoredResponse(platform, (IVersionTable) entry))
                .filter(response -> minecraftVersion == null || minecraftVersion.equals(response.getMinecraftVersion()))
                .toList());

        responses.sort(Comparator.comparing(response -> {
            if (platform.equals("vanilla"))
                return MinecraftVersionConverter.parse(response.getVersion());

            return new DefaultArtifactVersion(response.getVersion());
        }));

        Collections.reverse(responses);
        return responses;
    }

    private VersionResponse createStoredResponse(String platform, IVersionTable row) {
        VersionResponse response = row.toVersionResponse();
        response.setMinecraftVersion(MinecraftVersionResolver.resolve(platform, response.getVersion()));
        return response;
    }

    private boolean isLoaderPlatform(String platform) {
        return platform.equals("fabric") || platform.equals("quilt");
    }

    private List<MinecraftVersionsTable> getSupportedMinecraftVersions(String platform) {
        return DatabaseController.INSTANCE.getDB().getCollection(MinecraftVersionsTable.class).stream()
                .filter(version -> isSupportedMinecraftVersion(platform, version.getVersion()))
                .sorted(Comparator.comparing((MinecraftVersionsTable version) -> MinecraftVersionConverter.parse(version.getVersion())).reversed())
                .toList();
    }

    private boolean isSupportedMinecraftVersion(String platform, String version) {
        if (version.startsWith("3D"))
            return false;

        DefaultArtifactVersion current = new DefaultArtifactVersion(version);

        if (platform.equals("fabric"))
            return current.compareTo(new DefaultArtifactVersion("1.14")) >= 0 && !FabricMetaReader.isLowerThan(version);

        return current.compareTo(new DefaultArtifactVersion("1.18")) >= 0 && !QuiltMetaReader.isLowerThan(version);
    }

    private List<String> getLoaderVersions(Class<?> table) {
        return DatabaseController.INSTANCE.getDB().getCollection(table).stream()
                .map(entry -> ((IVersionTable) entry).toVersionResponse().getVersion())
                .filter(version -> !version.contains("+build"))
                .distinct()
                .sorted(Comparator.comparing(DefaultArtifactVersion::new).reversed())
                .toList();
    }

    private VersionResponse createLoaderResponse(String platform, MinecraftVersionsTable minecraft, String loaderVersion) {
        String gameVersion = minecraft.getVersion();

        String url = platform.equals("fabric")
                ? String.format("https://meta.fabricmc.net/v2/versions/loader/%s/%s/1.0.1/server/jar", gameVersion, loaderVersion)
                : String.format("https://maven.quiltmc.org/repository/release/org/quiltmc/quilt-loader/%s/", loaderVersion);

        return new VersionResponse(gameVersion + "+" + loaderVersion, "", url, minecraft.getType(), 0L, gameVersion);
    }

    public void start(int port) {
        MetaServer.LOGGER.info("Starting API Server on port {}", port);
        javalin.start(port);
    }

}

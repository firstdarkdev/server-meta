package dev.firstdark.servermeta.readers;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.firstdark.servermeta.Constants;
import dev.firstdark.servermeta.MetaServer;
import dev.firstdark.servermeta.database.DatabaseController;
import dev.firstdark.servermeta.database.tables.PaperVersionsTable;

import java.util.Set;
import java.util.stream.Collectors;

import static dev.firstdark.servermeta.utils.FileUtils.*;

/**
 * @author HypherionSA
 * Worker to pull paper versions and build the database for it
 */
public class PaperMetaReader extends Thread {

    private static final String API_URL = "https://fill.papermc.io/v3/projects/paper";

    public PaperMetaReader() {
        this.setName("Paper Meta Updater");
    }

    @Override
    public void run() {
        MetaServer.LOGGER.info("Start Refreshing Paper Meta");

        JsonElement response = gson.fromJson(getJson(API_URL + "/versions"), JsonElement.class);

        if (response instanceof JsonObject object)
            response = object.get("versions");

        if (!(response instanceof JsonArray versions)) {
            MetaServer.LOGGER.warn("Failed to retrieve Paper versions");
            return;
        }

        Set<String> cached = DatabaseController.INSTANCE.getDB().getCollection(PaperVersionsTable.class)
                .stream()
                .map(PaperVersionsTable::getVersion)
                .collect(Collectors.toSet());

        for (JsonElement versionElement : versions) {
            JsonObject meta = versionElement.getAsJsonObject();
            String version = meta.getAsJsonObject("version").get("id").getAsString();
            JsonArray buildIds = meta.getAsJsonArray("builds");

            if (buildIds == null || buildIds.asList().stream().allMatch(id -> cached.contains(version + "-" + id.getAsString())))
                continue;

            try {
                String versionUrl = String.format("%s/versions/%s/builds", API_URL, version);
                JsonElement buildsResponse = gson.fromJson(getJson(versionUrl), JsonElement.class);

                if (!(buildsResponse instanceof JsonArray builds)) {
                    MetaServer.LOGGER.warn("Failed to retrieve Paper builds for {}", version);
                    continue;
                }

                for (JsonElement element : builds) {
                    JsonObject build = element.getAsJsonObject();

                    String versionId = String.format("%s-%s", version, build.get("id").getAsString());

                    if (cached.contains(versionId))
                        continue;

                    if (!(build.get("downloads") instanceof JsonObject downloads)
                            || !(downloads.get("server:default") instanceof JsonObject application)
                            || !(application.get("checksums") instanceof JsonObject checksums)
                            || !checksums.has("sha256")
                            || !application.has("url")
                            || !application.has("size"))
                        continue;

                    String channel = build.get("channel").getAsString();
                    String type = switch (channel) {
                        case "STABLE", "RECOMMENDED" -> "default";
                        default -> "experimental";
                    };

                    PaperVersionsTable table = new PaperVersionsTable();
                    table.setVersion(versionId);
                    table.setSize(application.get("size").getAsLong());
                    table.setType(type);
                    table.setHash(checksums.get("sha256").getAsString());
                    table.setDownloadUrl(application.get("url").getAsString());

                    DatabaseController.INSTANCE.insertData(table);
                    cached.add(versionId);

                    MetaServer.LOGGER.warn("Added {} to cache", versionId);
                }
            } catch (Exception e) {
                MetaServer.LOGGER.error("Failed to refresh Paper builds for {}", version, e);
            }
        }
    }

}

package dev.firstdark.servermeta.readers;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import dev.firstdark.servermeta.MetaServer;
import dev.firstdark.servermeta.database.DatabaseController;
import dev.firstdark.servermeta.database.tables.QuiltVersionsTable;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static dev.firstdark.servermeta.utils.FileUtils.getJson;
import static dev.firstdark.servermeta.utils.FileUtils.gson;

/**
 * @author HypherionSA
 * Worker to pull quilt versions and build the database for it
 */
public class QuiltMetaReader extends Thread {

    public QuiltMetaReader() {
        this.setName("Quilt Meta Updater");
    }

    @Override
    public void run() {
        MetaServer.LOGGER.info("Start Refreshing Quilt Meta");
        try {
            JsonArray loaders = gson.fromJson(getJson("https://meta.quiltmc.org/v3/versions/loader"), JsonArray.class);
            if (loaders == null)
                return;

            Set<String> cached = DatabaseController.INSTANCE.getDB().getCollection(QuiltVersionsTable.class).stream().map(QuiltVersionsTable::getVersion).collect(Collectors.toSet());

            for (JsonElement element : loaders) {
                String version = element.getAsJsonObject().get("version").getAsString();
                if (version.contains("+build") || cached.contains(version))
                    continue;

                QuiltVersionsTable table = new QuiltVersionsTable();
                table.setVersion(version);
                DatabaseController.INSTANCE.insertData(table);
                cached.add(version);
                MetaServer.LOGGER.warn("Added Quilt loader {} to cache", version);
            }
        } catch (Exception e) {
            MetaServer.LOGGER.error("Failed to read quilt meta", e);
        }

        MetaServer.LOGGER.info("DONE");
    }

    public static boolean isLowerThan(String version) {
        if (!version.matches("\\d{2}w[0-9]+[a-z]?")) {
            return false;
        }

        Matcher matcher = Pattern.compile("(\\d{2})w([0-9]+)([a-z]?)").matcher(version);
        if (!matcher.find()) {
            return false;
        }

        int majorVersion = Integer.parseInt(matcher.group(1));
        int minorVersion = Integer.parseInt(matcher.group(2));

        return majorVersion * 100 + minorVersion < 2137;
    }
}

package net.silentchaos512.lib.resource;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.resource.ContextAwareReloadListener;
import org.apache.commons.io.IOUtils;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.MarkerManager;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Loads JSON files from a data pack folder and decodes them with a codec, like a simple datapack registry. Register an
 * instance as a server reload listener, sync the values to clients with a {@link DataResourcesPayload}, and pass
 * received payloads to {@link #handleSyncPacket}.
 * <p>
 * A file that fails to load is logged and skipped, so it can't stop the world from loading. Players can be told about
 * failed files with {@link #getErrorMessages}. Reads are thread-safe: loaded values are only ever replaced as a whole.
 *
 * @param <T> The value type
 */
public class DataResourceManager<T> extends ContextAwareReloadListener implements ResourceManagerReloadListener, Iterable<T> {
    private static final String UNKNOWN_PACK = "UNKNOWN PACK";

    private final Codec<T> codec;
    private final JsonExceptionFactory<?> exceptionFactory;
    private final String typeName;
    private final String dataPath;
    private final Marker logMarker;
    private final Logger logger;
    private final String modName;
    private final Codec<T> byNameCodec;

    /**
     * All loaded values. Never modified after it is published, only replaced as a whole, so other threads (like the
     * client's search tree builder) can read it while data is reloaded or synced.
     */
    private volatile Snapshot<T> snapshot = Snapshot.empty();
    private volatile List<Identifier> errorList = List.of();
    private volatile boolean reloading = false;

    /**
     * @param codec            Codec to decode values with
     * @param exceptionFactory Creates the exception thrown when a value fails to decode, e.g. {@code DataResourceException::new}
     * @param typeName         Name of the value type, used in logs and error messages (e.g. "material")
     * @param dataPath         Folder in data packs to load files from (e.g. "silentgear_materials")
     * @param logMarkerName    Name of the log marker
     * @param logger           Logger to log to
     * @param modName          Name of the mod, shown in error messages to players (e.g. "Silent Gear")
     */
    public DataResourceManager(Codec<T> codec, JsonExceptionFactory<?> exceptionFactory, String typeName, String dataPath, String logMarkerName, Logger logger, String modName) {
        this.codec = codec;
        this.exceptionFactory = exceptionFactory;
        this.typeName = typeName;
        this.dataPath = dataPath;
        this.logMarker = MarkerManager.getMarker(logMarkerName);
        this.logger = logger;
        this.modName = modName;
        this.byNameCodec = Identifier.CODEC.flatXmap(
                id -> Optional.ofNullable(get(id))
                        .map(DataResult::success)
                        .orElseGet(() -> DataResult.error(() -> "Unknown " + this.typeName + " key: " + id)),
                value -> Optional.ofNullable(getKey(value))
                        .map(DataResult::success)
                        .orElseGet(() -> DataResult.error(() -> "Unknown " + this.typeName + ": " + value))
        );
    }

    public String getTypeName() {
        return this.typeName;
    }

    public boolean isReloading() {
        return this.reloading;
    }

    //region Hooks for subclasses

    /**
     * Called for each value after it is decoded. Throw an exception to reject the value; it will be logged and added
     * to the error list.
     */
    public void validate(T value, JsonObject json) {
        // Do nothing
    }

    /**
     * Called for each value after it is validated, to attach data which is not part of the codec.
     */
    public void attachExtraData(T value, String packName, JsonObject json) {
        // Do nothing
    }

    /**
     * Values for which this returns false are skipped without counting as errors, e.g. to disable values in a config.
     */
    public boolean isResourceEnabled(T value) {
        return true;
    }

    /**
     * Called before the values are reloaded.
     */
    public void onReloadPre() {
        // Do nothing
    }

    /**
     * Called after the values are reloaded. Values found to be invalid here can be removed with
     * {@link #removeInvalid}.
     */
    public void onReloadPost() {
        // Do nothing
    }

    //endregion

    //region Accessors

    /**
     * A codec which encodes values as their keys. Values must be loaded before this is used.
     */
    public Codec<T> byNameCodec() {
        return this.byNameCodec;
    }

    @Nullable
    public T get(Identifier key) {
        return this.snapshot.byKey().get(key);
    }

    @Nullable
    public Identifier getKey(T value) {
        return this.snapshot.byValue().get(value);
    }

    public String getPackName(T value) {
        var data = this.snapshot;
        var key = data.byValue().get(value);
        if (key != null) {
            return data.packNameByKey().getOrDefault(key, UNKNOWN_PACK);
        }
        return UNKNOWN_PACK;
    }

    public boolean containsKey(Identifier key) {
        return this.snapshot.byKey().containsKey(key);
    }

    /**
     * @return An unmodifiable view of the keys, which will not change if values are reloaded
     */
    public Set<Identifier> keySet() {
        return this.snapshot.byKey().keySet();
    }

    /**
     * @return An unmodifiable view of the entries, which will not change if values are reloaded
     */
    public Set<Map.Entry<Identifier, T>> entrySet() {
        return this.snapshot.byKey().entrySet();
    }

    /**
     * @return An unmodifiable map of all values, which will not change if values are reloaded
     */
    public Map<Identifier, T> copyOfMap() {
        return this.snapshot.byKey();
    }

    public Optional<T> getRandom(RandomSource random) {
        return Util.getRandomSafe(this.snapshot.values(), random);
    }

    public int size() {
        return this.snapshot.values().size();
    }

    @Override
    public Iterator<T> iterator() {
        return this.snapshot.values().iterator();
    }

    public Stream<T> stream() {
        return this.snapshot.values().stream();
    }

    /**
     * Messages to show a player (typically on login) if any files failed to load. The returned collection is mutable,
     * so subclasses may append their own messages.
     */
    public Collection<Component> getErrorMessages(ServerPlayer player) {
        var errors = this.errorList;
        if (!errors.isEmpty()) {
            String listStr = errors.stream().map(Identifier::toString).collect(Collectors.joining(", "));
            return new ArrayList<>(List.of(
                    Component.literal("[" + this.modName + "] The following " + this.typeName + "s failed to load, check your log file:")
                            .withStyle(ChatFormatting.RED),
                    Component.literal(listStr)
            ));
        }
        return new ArrayList<>();
    }

    //endregion

    //region Loading

    @Override
    public void onResourceManagerReload(ResourceManager resourceManager) {
        Gson gson = (new GsonBuilder()).setPrettyPrinting().disableHtmlEscaping().create();
        Map<Identifier, Resource> resources = resourceManager.listResources(this.dataPath, s -> s.toString().endsWith(".json"));

        onReloadPre();
        this.reloading = true;

        try {
            Map<Identifier, T> byKey = new LinkedHashMap<>();
            Map<Identifier, String> packNameByKey = new HashMap<>();
            List<Identifier> errors = new ArrayList<>();
            this.logger.info(this.logMarker, "Reloading {} files", this.typeName);
            var ops = RegistryOps.create(JsonOps.INSTANCE, getDecodingLookup());

            for (Map.Entry<Identifier, Resource> entry : resources.entrySet()) {
                Identifier id = entry.getKey();
                String path = id.getPath().substring(this.dataPath.length() + 1, id.getPath().length() - ".json".length());
                Identifier name = Identifier.fromNamespaceAndPath(id.getNamespace(), path);
                Resource resource = entry.getValue();
                String packName = resource.sourcePackId();

                // One bad file must not fail the whole reload, which would stop the world from loading
                try {
                    JsonObject json;
                    try (InputStream stream = resource.open()) {
                        json = GsonHelper.fromJson(gson, IOUtils.toString(stream, StandardCharsets.UTF_8), JsonObject.class);
                    }

                    if (json == null) {
                        this.logger.error(this.logMarker, "Could not load {} \"{}\" as it's null or empty", this.typeName, name);
                        errors.add(name);
                        continue;
                    }

                    var value = tryDecode(ops, name, packName, json);
                    validate(value, json);
                    attachExtraData(value, packName, json);
                    if (!isResourceEnabled(value)) {
                        this.logger.info(this.logMarker, "Skipping {} \"{}\" as it is disabled", this.typeName, name);
                        continue;
                    }
                    if (byKey.putIfAbsent(name, value) != null) {
                        throw new IllegalArgumentException("Duplicate " + this.typeName + ": " + name);
                    }
                    packNameByKey.put(name, packName);
                } catch (IOException | RuntimeException ex) {
                    this.logger.error(this.logMarker, "Could not load {} \"{}\" from pack \"{}\", skipping it", this.typeName, name, packName, ex);
                    errors.add(name);
                }
            }

            this.snapshot = Snapshot.of(byKey, packNameByKey);
            this.errorList = List.copyOf(errors);

            if (errors.isEmpty()) {
                this.logger.info(this.logMarker, "Decoded {} {}s", byKey.size(), this.typeName);
            } else {
                this.logger.error(this.logMarker, "Decoded {} {}s, {} failed to load: {}", byKey.size(), this.typeName, errors.size(), errors);
            }
        } finally {
            this.reloading = false;
        }

        onReloadPost();
    }

    /**
     * Removes a value that loaded successfully but was found to be invalid later. The key is added to the error list
     * shown to players on login.
     */
    protected void removeInvalid(Identifier key) {
        synchronized (this) {
            var data = this.snapshot;
            if (data.byKey().containsKey(key)) {
                Map<Identifier, T> byKey = new LinkedHashMap<>(data.byKey());
                byKey.remove(key);
                this.snapshot = Snapshot.of(byKey, data.packNameByKey());
            }
            if (!this.errorList.contains(key)) {
                List<Identifier> errors = new ArrayList<>(this.errorList);
                errors.add(key);
                this.errorList = List.copyOf(errors);
            }
        }
    }

    /**
     * The lookup to decode data with. This must be the lookup of the reload in progress, which NeoForge injects
     * before reloading, so that tags (in ingredients, for example) are bound. Data decoded with a lookup created
     * separately (like {@link VanillaRegistries#createWorldLookup()}) has tags that can never be read.
     */
    private HolderLookup.Provider getDecodingLookup() {
        HolderLookup.Provider lookup = getRegistryLookup();
        if (lookup == RegistryAccess.EMPTY) {
            // Not reloading through the server (should not happen), so tags will not be available
            this.logger.warn(this.logMarker, "No registry lookup available while reloading {}s, tags in {}s will not work", this.typeName, this.typeName);
            return VanillaRegistries.createWorldLookup();
        }
        return allowMissingTags(lookup);
    }

    /**
     * Wraps a lookup so that tags which do not exist still decode, as an unbound tag that can't be read. Without this,
     * one data file referencing a tag no mod adds would fail to load. Subclasses may want to find values with such tags
     * in {@link #onReloadPost()} and remove them with {@link #removeInvalid}.
     *
     * @param lookup The lookup to wrap
     * @return A lookup that never fails to find a tag
     */
    public static HolderLookup.Provider allowMissingTags(HolderLookup.Provider lookup) {
        return HolderLookup.Provider.create(lookup.listRegistries()
                .<HolderLookup.RegistryLookup<?>>map(DataResourceManager::allowMissingTags));
    }

    private static <T> HolderLookup.RegistryLookup<T> allowMissingTags(HolderLookup.RegistryLookup<T> lookup) {
        return new HolderLookup.RegistryLookup.Delegate<>() {
            @Override
            public HolderLookup.RegistryLookup<T> parent() {
                return lookup;
            }

            @SuppressWarnings("deprecation")
            @Override
            public Optional<HolderSet.Named<T>> get(TagKey<T> id) {
                return lookup.get(id).or(() -> Optional.of(HolderSet.emptyNamed(lookup, id)));
            }
        };
    }

    @SuppressWarnings("OptionalGetWithoutIsPresent")
    private T tryDecode(DynamicOps<JsonElement> ops, Identifier name, String packName, JsonObject json) {
        this.logger.debug(this.logMarker, "Decoding {} \"{}\" in pack \"{}\"", this.typeName, name, packName);

        DataResult<Pair<T, JsonElement>> result;
        try {
            result = this.codec.decode(ops, json);
        } catch (Exception ex) {
            throw this.exceptionFactory.create(name, packName, ex);
        }

        if (result.isSuccess()) {
            return result.result().get().getFirst();
        } else {
            var cause = new JsonSyntaxException(result.error().get().message());
            throw this.exceptionFactory.create(name, packName, cause);
        }
    }

    //endregion

    //region Syncing

    /**
     * Replaces the values with those sent by the server. Pack names are kept, since the server does not send them.
     */
    public void handleSyncPacket(DataResourcesPayload<T> data, IPayloadContext ctx) {
        var snapshot = Snapshot.of(data.values(), this.snapshot.packNameByKey());
        this.snapshot = snapshot;
        this.logger.info(this.logMarker, "Received {} {}s from server", snapshot.byKey().size(), this.typeName);
    }

    //endregion

    @FunctionalInterface
    public interface JsonExceptionFactory<E extends RuntimeException> {
        E create(Identifier resourceName, String packName, Throwable cause);
    }

    private record Snapshot<T>(
            Map<Identifier, T> byKey,
            Map<T, Identifier> byValue,
            Map<Identifier, String> packNameByKey,
            List<T> values
    ) {
        static <T> Snapshot<T> empty() {
            return new Snapshot<>(Map.of(), Map.of(), Map.of(), List.of());
        }

        static <T> Snapshot<T> of(Map<Identifier, T> byKey, Map<Identifier, String> packNameByKey) {
            Map<Identifier, T> keys = new LinkedHashMap<>(byKey);
            // By identity, like vanilla registries, so values which are equal but loaded from different files keep their own keys
            Map<T, Identifier> values = new IdentityHashMap<>();
            keys.forEach((key, value) -> values.put(value, key));
            return new Snapshot<>(
                    Collections.unmodifiableMap(keys),
                    Collections.unmodifiableMap(values),
                    Collections.unmodifiableMap(new HashMap<>(packNameByKey)),
                    List.copyOf(keys.values())
            );
        }
    }
}

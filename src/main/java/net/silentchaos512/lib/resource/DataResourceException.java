package net.silentchaos512.lib.resource;

import net.minecraft.resources.Identifier;

/**
 * Thrown when a data resource can't be decoded. Can be passed to {@link DataResourceManager} as its exception factory
 * with {@code DataResourceException::new}, or subclassed.
 */
public class DataResourceException extends RuntimeException {
    public DataResourceException(Identifier resourceName, String packName, Throwable cause) {
        super("Error loading \"" + resourceName + "\" from pack \"" + packName + "\": " + cause.getMessage(), cause);
    }
}

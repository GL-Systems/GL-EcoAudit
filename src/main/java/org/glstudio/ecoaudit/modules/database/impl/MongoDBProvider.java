package org.glstudio.ecoaudit.modules.database.impl;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import lombok.Getter;
import org.bson.Document;
import org.glstudio.ecoaudit.modules.database.DatabaseManager;
import org.glstudio.ecoaudit.modules.database.DatabaseProvider;
import org.glstudio.nexus.storage.MongoConnector;


/**
 * MongoDB backend.
 */
@Getter
public class MongoDBProvider implements DatabaseProvider {

    private final MongoConnector.Handle handle;

    /**
     * Wraps a connection opened by {@link DatabaseManager}.
     *
     * @param handle the connection
     */
    public MongoDBProvider(MongoConnector.Handle handle) {
        this.handle = handle;
    }

    @Override
    public void shutdown() {
        if (handle != null) {
            handle.close();
        }
    }

    @Override
    public boolean isInitialized() {
        return handle != null;
    }

    /**
     * Returns the database.
     *
     * @return the database, {@code null} before {@link #initialize()}
     */
    public MongoDatabase getDatabase() {
        return handle == null ? null : handle.database();
    }

    /**
     * Returns a collection of the database.
     *
     * @param name the collection name
     * @return the collection
     */
    public MongoCollection<Document> getCollection(String name) {
        return handle.database().getCollection(name);
    }
}

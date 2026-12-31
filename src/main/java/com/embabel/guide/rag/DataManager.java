package com.embabel.guide.rag;

import com.embabel.agent.api.identity.User;
import com.embabel.agent.api.reference.LlmReference;
import com.embabel.agent.api.reference.LlmReferenceProviders;
import com.embabel.agent.rag.ingestion.DirectoryParsingResult;
import com.embabel.agent.rag.ingestion.HierarchicalContentReader;
import com.embabel.agent.rag.store.ChunkingContentElementRepository;
import com.embabel.agent.rag.store.ContentElementRepositoryInfo;
import com.embabel.guide.GuideProperties;
import org.springframework.lang.NonNull;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

/**
 * Exposes references and RAG configuration.
 * Depends on {@link ChunkingContentElementRepository} from the rag-core library,
 * so any backend implementing that interface (e.g. DrivineStore for Neo4j) can be
 * plugged in without changes here.
 * Ingest decisions live in {@link GuideContentIngestor}.
 */
@Service
public class DataManager {

    private final List<LlmReference> references;
    private final ChunkingContentElementRepository store;
    private final GuideContentIngestor ingestor;

    public DataManager(
            ChunkingContentElementRepository store,
            GuideProperties guideProperties,
            HierarchicalContentReader hierarchicalContentReader
    ) {
        this.store = store;
        this.references = LlmReferenceProviders.fromYmlFile(guideProperties.getReferencesFile());
        this.ingestor = new GuideContentIngestor(store, guideProperties, hierarchicalContentReader);
        store.provision();
        // Ingestion on startup is now handled by IngestionRunner (ApplicationRunner)
        // which is activated by guide.reload-content-on-startup=true
    }

    public ContentElementRepositoryInfo getStats() {
        return store.info();
    }

    /** Convenience for tests that cannot reference Stats (e.g. Kotlin). */
    public int getDocumentCount() {
        return store.info().getDocumentCount();
    }

    /** Convenience for tests that cannot reference Stats (e.g. Kotlin). */
    public int getChunkCount() {
        return store.info().getChunkCount();
    }

    @NonNull
    public List<LlmReference> referencesForAllUsers() {
        return Collections.unmodifiableList(references);
    }

    @NonNull
    public List<LlmReference> referencesForUser(@Nullable User user) {
        // Presently we have no user-specific references
        return referencesForAllUsers();
    }

    public void provisionDatabase() {
        store.provision();
    }

    /**
     * Read all files under this directory on this local machine.
     * Each document is written individually so a single failure does not
     * prevent the remaining documents from being ingested.
     *
     * @param dir             absolute path
     * @param failedDocuments collector for per-document failures (mutated)
     * @return the parsing result (may still be useful even when some documents failed)
     */
    public DirectoryParsingResult ingestDirectory(String dir, List<IngestionFailure> failedDocuments) {
        return ingestor.ingestDirectory(dir, failedDocuments);
    }

    /**
     * Ingest the page at the given URL
     *
     * @param url the URL to ingest
     */
    public void ingestPage(String url) {
        ingestor.ingestPage(url);
    }

    /**
     * Load all referenced URLs and directories from configuration.
     * Each item is ingested independently -- a single failure never prevents
     * the remaining items from being processed.
     *
     * @return structured result with loaded/failed URLs and directories (with reasons)
     */
    public IngestionResult loadReferences() {
        return ingestor.loadReferences();
    }

}

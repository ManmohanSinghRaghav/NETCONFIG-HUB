package com.netconfighub.configuration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.MissingNode;
import com.netconfighub.common.InvalidConfigurationException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Service;

@Service
public class ConfigurationDiffService {
    private final ConfigurationService configurations;
    private final ObjectMapper objectMapper;

    public ConfigurationDiffService(ConfigurationService configurations, ObjectMapper objectMapper) {
        this.configurations = configurations;
        this.objectMapper = objectMapper;
    }

    public List<ConfigurationDifference> compare(Long configurationId, int fromVersion, int toVersion) {
        ConfigurationVersionResponse from = configurations.getVersion(configurationId, fromVersion);
        ConfigurationVersionResponse to = configurations.getVersion(configurationId, toVersion);
        if (from.configurationFormat() != ConfigurationFormat.JSON
                || to.configurationFormat() != ConfigurationFormat.JSON) {
            throw new InvalidConfigurationException("Configuration diff currently supports JSON versions only");
        }
        try {
            var strictReader = objectMapper.reader()
                    .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .with(JsonParser.Feature.STRICT_DUPLICATE_DETECTION);
            JsonNode left = strictReader.readTree(from.configurationContent());
            JsonNode right = strictReader.readTree(to.configurationContent());
            List<ConfigurationDifference> differences = new ArrayList<>();
            compareNodes("", left, right, differences);
            return differences;
        } catch (Exception exception) {
            if (exception instanceof InvalidConfigurationException invalid) {
                throw invalid;
            }
            throw new InvalidConfigurationException("Unable to compare configuration JSON", exception);
        }
    }

    private void compareNodes(String path, JsonNode left, JsonNode right,
                              List<ConfigurationDifference> differences) {
        if (left.equals(right)) {
            differences.add(new ConfigurationDifference(pathOrRoot(path), DifferenceType.UNCHANGED, left, right));
            return;
        }
        if (left.isObject() && right.isObject()) {
            Map<String, JsonNode> leftFields = fields(left);
            Map<String, JsonNode> rightFields = fields(right);
            var keys = new java.util.TreeSet<String>();
            keys.addAll(leftFields.keySet());
            keys.addAll(rightFields.keySet());
            for (String key : keys) {
                compareNodes(path + "/" + escapePointer(key),
                        leftFields.getOrDefault(key, MissingNode.getInstance()),
                        rightFields.getOrDefault(key, MissingNode.getInstance()), differences);
            }
            if (keys.isEmpty()) {
                differences.add(new ConfigurationDifference(pathOrRoot(path), DifferenceType.UNCHANGED, left, right));
            }
            return;
        }
        if (left.isArray() && right.isArray()) {
            int count = Math.max(left.size(), right.size());
            for (int index = 0; index < count; index++) {
                JsonNode before = index < left.size() ? left.get(index) : MissingNode.getInstance();
                JsonNode after = index < right.size() ? right.get(index) : MissingNode.getInstance();
                compareNodes(path + "/" + index, before, after, differences);
            }
            if (count == 0) {
                differences.add(new ConfigurationDifference(pathOrRoot(path), DifferenceType.UNCHANGED, left, right));
            }
            return;
        }
        DifferenceType type = left.isMissingNode() ? DifferenceType.ADDED
                : right.isMissingNode() ? DifferenceType.REMOVED : DifferenceType.MODIFIED;
        differences.add(new ConfigurationDifference(pathOrRoot(path), type, visible(left), visible(right)));
    }

    private Map<String, JsonNode> fields(JsonNode node) {
        Map<String, JsonNode> fields = new TreeMap<>();
        node.fields().forEachRemaining(entry -> fields.put(entry.getKey(), entry.getValue()));
        return fields;
    }

    private JsonNode visible(JsonNode node) {
        return node.isMissingNode() ? null : node;
    }

    private String pathOrRoot(String path) {
        return path.isEmpty() ? "/" : path;
    }

    private String escapePointer(String key) {
        return key.replace("~", "~0").replace("/", "~1");
    }
}

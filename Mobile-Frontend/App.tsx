
import React, { useEffect, useState } from "react";

import {
  ActivityIndicator,
  Alert,
  Button,
  FlatList,
  SafeAreaView,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from "react-native";

import { File } from "expo-file-system";

import {
  Answer,
  Contract,
  getContracts,
  uploadContract,
  askQuestion,
} from "./src/services/api";

export default function App() {
  const [contracts, setContracts] = useState<Contract[]>([]);
  const [selectedContract, setSelectedContract] =
    useState<Contract | null>(null);

  const [question, setQuestion] = useState("");
  const [answer, setAnswer] = useState<Answer | null>(null);

  const [loading, setLoading] = useState(false);

  // Retrieve all contracts from the backend
  async function loadContracts() {
    try {
      const data = await getContracts();
      setContracts(data);
    } catch (error) {
      console.error("Loading contracts error:", error);
      Alert.alert("Error", String(error));
    }
  }

  useEffect(() => {
    loadContracts();
  }, []);

  // Select and upload a PDF using Expo FileSystem
  async function handleUpload() {
    try {
      const result = await File.pickFileAsync({
        mimeTypes: ["application/pdf"],
      });

      // User cancelled the picker
      if (result.canceled) {
        return;
      }

      // The selected file is already an Expo File object
      const file = result.result;

      console.log("Selected PDF:", {
        name: file.name,
        uri: file.uri,
        type: file.type,
        size: file.size,
      });

      if (!file.uri) {
        throw new Error("The selected PDF has no valid URI.");
      }

      if (
        file.type &&
        file.type !== "application/pdf"
      ) {
        throw new Error("Please select a valid PDF file.");
      }

      setLoading(true);

      console.log("Starting PDF upload...");

      // Pass the File object directly to the API
      const uploadedContract = await uploadContract(file);

      console.log("Upload successful:", uploadedContract);

      setSelectedContract(uploadedContract);
      setAnswer(null);

      await loadContracts();

      Alert.alert(
        "Success",
        `Contract ${uploadedContract.id} uploaded successfully!`
      );

    } catch (error) {
      console.error("PDF upload error:", error);

      Alert.alert(
        "Upload failed",
        error instanceof Error ? error.message : String(error)
      );

    } finally {
      setLoading(false);
    }
  }

  // Ask a question about the selected contract
  async function handleAsk() {
    if (!selectedContract) {
      Alert.alert("Error", "Select a contract first.");
      return;
    }

    if (!question.trim()) {
      Alert.alert("Error", "Enter a question.");
      return;
    }

    try {
      setLoading(true);
      setAnswer(null);

      const result = await askQuestion(
        selectedContract.id,
        question.trim()
      );

      setAnswer(result);

    } catch (error) {
      console.error("Question error:", error);
      Alert.alert("Question failed", String(error));

    } finally {
      setLoading(false);
    }
  }

  return (
    <SafeAreaView style={styles.container}>
      <ScrollView contentContainerStyle={styles.content}>

        <Text style={styles.title}>Contract Q&A</Text>

        <Text style={styles.subtitle}>
          Upload a contract and ask questions about its content.
        </Text>

        {/* PDF upload */}
        <View style={styles.section}>
          <Text style={styles.heading}>Upload a contract</Text>

          <Button
            title="Select PDF"
            onPress={handleUpload}
            disabled={loading}
          />
        </View>

        {/* Contract list */}
        <View style={styles.section}>
          <Text style={styles.heading}>Your contracts</Text>

          <FlatList
            data={contracts}
            scrollEnabled={false}
            keyExtractor={(item) => String(item.id)}
            ListEmptyComponent={
              <Text>No contracts uploaded yet.</Text>
            }
            renderItem={({ item }) => (
              <TouchableOpacity
                style={[
                  styles.contract,
                  selectedContract?.id === item.id &&
                    styles.selectedContract,
                ]}
                onPress={() => {
                  setSelectedContract(item);
                  setAnswer(null);
                }}
              >
                <Text style={styles.contractName}>
                  {item.originalFileName}
                </Text>

                <Text>Status: {item.status}</Text>

                <Text>Contract ID: {item.id}</Text>
              </TouchableOpacity>
            )}
          />
        </View>

        {/* Question section */}
        {selectedContract && (
          <View style={styles.section}>
            <Text style={styles.heading}>
              Ask about {selectedContract.originalFileName}
            </Text>

            <TextInput
              style={styles.input}
              value={question}
              onChangeText={setQuestion}
              placeholder="Can I terminate this contract early?"
              multiline
            />

            <Button
              title="Ask AI"
              onPress={handleAsk}
              disabled={loading}
            />
          </View>
        )}

        {/* Loading indicator */}
        {loading && (
          <ActivityIndicator size="large" />
        )}

        {/* Answer and citations */}
        {answer && (
          <View style={styles.section}>
            <Text style={styles.heading}>Answer</Text>

            <Text style={styles.answer}>
              {answer.answer}
            </Text>

            <Text style={styles.heading}>Sources</Text>

            {answer.citations.length === 0 ? (
              <Text>No relevant sources were found.</Text>
            ) : (
              answer.citations.map((citation) => (
                <View
                  key={citation.chunkId}
                  style={styles.citation}
                >
                  <Text style={styles.contractName}>
                    {citation.source} — Page {citation.pageNumber}
                  </Text>

                  <Text>{citation.excerpt}</Text>
                </View>
              ))
            )}
          </View>
        )}

      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: "#F5F6FA",
  },

  content: {
    padding: 20,
  },

  title: {
    fontSize: 28,
    fontWeight: "bold",
    marginBottom: 8,
  },

  subtitle: {
    color: "#666",
    marginBottom: 24,
  },

  section: {
    backgroundColor: "white",
    padding: 16,
    borderRadius: 12,
    marginBottom: 18,
    gap: 12,
  },

  heading: {
    fontSize: 18,
    fontWeight: "600",
  },

  contract: {
    padding: 12,
    borderWidth: 1,
    borderColor: "#DDD",
    borderRadius: 8,
    marginBottom: 8,
    gap: 4,
  },

  selectedContract: {
    borderColor: "#2563EB",
    backgroundColor: "#EFF6FF",
  },

  contractName: {
    fontWeight: "600",
  },

  input: {
    minHeight: 90,
    borderWidth: 1,
    borderColor: "#DDD",
    borderRadius: 8,
    padding: 12,
    textAlignVertical: "top",
  },

  answer: {
    lineHeight: 23,
    fontSize: 15,
  },

  citation: {
    padding: 12,
    backgroundColor: "#F5F6FA",
    borderRadius: 8,
    gap: 8,
  },
});

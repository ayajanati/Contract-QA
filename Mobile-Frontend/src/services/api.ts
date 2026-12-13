import { fetch } from "expo/fetch";
import { File } from "expo-file-system";


// Use the actual Wi-Fi IPv4 address of your Windows computer
const API_URL = (
  process.env.EXPO_PUBLIC_API_URL ??
  "http://localhost:8080/api"
).replace(/\/$/, "");

export interface Contract {
  id: number;
  originalFileName: string;
  uploadedAt: string;
  status: string;
}

export interface Citation {
  source: string;
  chunkId: string;
  pageNumber: number;
  excerpt: string;
}

export interface Answer {
  contractId: number;
  question: string;
  answer: string;
  citations: Citation[];
}

// Retrieve all contracts
export async function getContracts(): Promise<Contract[]> {
  const response = await fetch(`${API_URL}/contracts`);

  if (!response.ok) {
    throw new Error(`Unable to retrieve contracts: ${response.status}`);
  }

  return response.json();
}

// Upload a PDF

export async function uploadContract(
  pdfFile: File
): Promise<Contract> {

  console.log("Uploading PDF:", {
    name: pdfFile.name,
    uri: pdfFile.uri,
    size: pdfFile.size,
  });

  const formData = new FormData();
  formData.append("file", pdfFile);

  const response = await fetch(`${API_URL}/contracts`, {
    method: "POST",
    headers: {
      Accept: "application/json",
    },
    body: formData,
  });

  if (!response.ok) {
    const error = await response.text();
    throw new Error(`Upload failed (${response.status}): ${error}`);
  }

  return response.json();
}



// Ask a question about a contract
export async function askQuestion(
  contractId: number,
  question: string
): Promise<Answer> {

  const response = await fetch(
    `${API_URL}/contracts/${contractId}/questions`,
    {
      method: "POST",
      headers: {
        Accept: "application/json",
        "Content-Type": "application/json",
      },
      body: JSON.stringify({ question }),
    }
  );

  if (!response.ok) {
    const error = await response.text();
    throw new Error(`Question failed (${response.status}): ${error}`);
  }

  return response.json();
}

# Contract QA — AI-Powered Contract Intelligence

<p align="center">
  <strong>Ask questions. Understand contracts. Get context-grounded answers.</strong>
</p>

<p align="center">
  A Retrieval-Augmented Generation (RAG) application that transforms static contract documents into an interactive question-answering experience.
</p>

---

## Overview

Understanding a contract often means searching through lengthy documents, locating specific clauses, and manually interpreting legal or contractual information.

**Contract QA** aims to make this process easier.

It is an AI-powered application that allows users to upload PDF contracts and ask questions about their content using natural language. Instead of relying only on a language model's general knowledge, the system retrieves relevant information from the uploaded document and uses that context to generate answers.

The project brings together three complementary components:

- **A Spring Boot backend** responsible for document management, RAG processing, and API services.
- **A React Native mobile application** providing the user-facing experience.
- **A Python evaluation pipeline** using RAGAS to assess the quality of the RAG system.

The objective is not simply to generate answers, but to make those answers relevant to the content of the source documents.

## Key Features

- **Contract management:** Upload, retrieve, and manage PDF contracts.
- **Natural-language question answering:** Ask questions about a contract without manually searching through every page.
- **Retrieval-Augmented Generation:** Retrieve relevant document context before generating an answer.
- **Context-grounded responses:** Generate answers using information retrieved from the contract.
- **Mobile interface:** Interact with the contract question-answering system through an Expo / React Native application.
- **RAG evaluation:** Evaluate the system using a dedicated Python pipeline and RAGAS.

## How It Works

Contract QA follows a Retrieval-Augmented Generation workflow.

Instead of sending an entire contract directly to the language model for every question, the system retrieves relevant document content and uses it as context.

### RAG Pipeline

```mermaid
flowchart TD
    A["User uploads a PDF contract"] --> B["Spring Boot Backend"]
    B --> C["Document Processing"]
    C --> D["Text Extraction and Chunking"]
    D --> E["Embedding Generation"]
    E --> F[("PostgreSQL + pgvector")]
    
    G["User asks a question"] --> H["Question Processing"]
    H --> I["Retrieve Relevant Document Chunks"]
    F --> I
    I --> J["Retrieved Context + Question"]
    J --> K["Google Gemini"]
    K --> L["Generated Answer"]
    L --> M["Response to Mobile Application"]
```

### Workflow Explanation

**1. Document ingestion**

The user uploads a PDF contract through the application. The backend receives and processes the document.

**2. Text extraction and chunking**

The document content is extracted and divided into smaller text segments, making relevant information easier to retrieve.

**3. Embedding generation and storage**

The text segments are converted into vector embeddings and stored in PostgreSQL using pgvector.

**4. Question submission**

The user submits a natural-language question about the contract.

**5. Context retrieval**

The backend searches the vector database for document segments relevant to the question.

**6. Answer generation**

The retrieved context and the user's question are provided to Google Gemini to generate a response grounded in the available contract information.

**7. Response delivery**

The generated response is returned through the backend API to the mobile application.

## System Architecture

The project is organized into three independent but connected components.

```mermaid
flowchart TB
    U["User"]
    M["Mobile Application<br/>React Native + Expo"]
    API["Spring Boot REST API<br/>Java 21 + Spring AI"]
    DB[("PostgreSQL + pgvector")]
    AI["Google Gemini"]
    EV["Python RAGAS Evaluation"]

    U <--> M
    M <--> API
    API <--> DB
    API <--> AI
    EV --> API
    EV --> DB
```

### 1. Backend — Spring Boot

The backend is the core of the application. It exposes REST endpoints and coordinates contract management, document processing, retrieval, and AI-powered question answering.

**Technologies:**
- Java 21
- Spring Boot
- Spring AI
- Maven
- PostgreSQL
- pgvector
- Google Gemini

**Main API endpoints:**

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/contracts` | Upload a PDF contract |
| GET | `/api/contracts` | Retrieve contracts |
| GET | `/api/contracts/{id}` | Retrieve a specific contract |
| DELETE | `/api/contracts/{id}` | Delete a contract |
| POST | `/api/contracts/{id}/questions` | Ask a question about a contract |
| POST | `/api/evaluation/contracts/{id}/questions` | Submit a question through the evaluation endpoint |

### 2. Mobile Application — React Native

The mobile application provides the interface through which users interact with Contract QA.

It communicates with the Spring Boot backend through HTTP API requests.

**Technologies:**
- React Native
- Expo
- TypeScript
- npm

### 3. Evaluation — Python and RAGAS

A RAG system needs more than a working question-answering endpoint. Its retrieval and generation quality should also be evaluated.

For this purpose, the project includes a separate Python evaluation component.

It uses:
- Python
- RAGAS
- Google Gemini
- Pandas
- Requests
- python-dotenv

The evaluation pipeline uses a test dataset containing questions and reference information, sends questions to the backend, collects the generated answers and retrieved contexts, and evaluates the available results using RAGAS.

This component makes it possible to assess the system systematically rather than relying only on manual testing.

## Technology Stack

| Component | Technologies |
|---|---|
| Backend | Java 21, Spring Boot, Spring AI, Maven |
| AI model | Google Gemini |
| Database | PostgreSQL, pgvector |
| Mobile | React Native, Expo, TypeScript |
| Evaluation | Python, RAGAS, Pandas |
| API communication | REST, HTTP |

## Repository Structure

```text
Contract-QA/
│
├── SpringBoot-Backend/
│   ├── src/
│   │   ├── main/
│   │   └── test/
│   ├── storage/
│   │   └── contracts/
│   │       └── sample-lease.pdf
│   ├── pom.xml
│   └── ...
│
├── Mobile-Frontend/
│   ├── src/
│   ├── App.tsx
│   ├── package.json
│   ├── package-lock.json
│   └── ...
│
├── contractqa-evaluation/
│   ├── run_evaluation.py
│   ├── test_cases.csv
│   ├── requirements.txt
│   ├── .env.example
│   └── ...
│
├── .gitignore
└── README.md
```

*Note: The sample lease is a synthetic document created for development and evaluation. It is included as a test fixture, not as a real user contract. Other uploaded documents and local evaluation outputs are excluded from version control.*

## Getting Started

Follow the instructions below to configure and run each component.

### Prerequisites

Make sure you have installed:

- Java Development Kit (JDK) 21
- Apache Maven
- Node.js and npm
- Python
- PostgreSQL with the pgvector extension
- A Google Gemini API key

### 1. Clone the Repository

```bash
git clone https://github.com/ayajanati/Contract-QA.git
cd Contract-QA
```

### 2. Configure and Run the Backend

Navigate to the backend directory:

```bash
cd SpringBoot-Backend
```

Create and configure the PostgreSQL database required by the application. Ensure that pgvector is installed and enabled, and that the database schema is initialized according to the backend configuration.

Configure the environment variables expected by `application.properties`:

```text
GEMINI_API_KEY=your_gemini_api_key
TRANSLATOR_PASSWORD=your_database_password
```

Make sure the database connection settings match your local PostgreSQL configuration.

Start the backend using Maven:

```bash
mvn spring-boot:run
```

The API is configured to run on:

```text
http://localhost:8080
```

### 3. Configure and Run the Mobile Application

Open another terminal and navigate to the mobile directory:

```bash
cd Mobile-Frontend
```

Install dependencies:

```bash
npm install
```

Configure the backend API URL in the mobile application's API service.

For a local development environment, the API base URL should point to:

```text
http://localhost:8080/api
```

For a physical mobile device, use your computer's local network IP address instead of `localhost`. Make sure the phone and computer are connected to the same network.

Start Expo:

```bash
npx expo start
```

Follow the instructions displayed in the terminal to launch the application on an emulator or compatible mobile device.

### 4. Configure and Run the RAGAS Evaluation

Open another terminal:

```bash
cd contractqa-evaluation
```

Create a virtual environment:

```bash
python -m venv .venv
```

Activate it on Windows PowerShell:

```powershell
.\.venv\Scripts\Activate.ps1
```

On macOS or Linux:

```bash
source .venv/bin/activate
```

Install the dependencies:

```bash
pip install -r requirements.txt
```

Configure the environment variables expected by `run_evaluation.py`, including the Google API key, backend URL, and contract ID.

Before running the evaluation, make sure:

- PostgreSQL is running.
- The backend is running.
- The sample contract has been uploaded and processed.
- Its document chunks and embeddings are available in the vector database.
- The contract ID in the evaluation configuration corresponds to the ingested contract.
- The evaluation dataset is available.

Run the evaluation:

```bash
python run_evaluation.py
```

The evaluation outputs are generated locally and are excluded from Git version control.

## Evaluation and Quality Assurance

Evaluating a RAG application requires examining both retrieval quality and the quality of generated responses.

This project uses RAGAS as its evaluation framework to assess the RAG pipeline with a dedicated test dataset.

The evaluation process involves:

1. Preparing test questions and reference information.
2. Sending questions to the backend evaluation endpoint.
3. Collecting generated answers and retrieved contexts.
4. Evaluating the collected results using the configured RAGAS metrics.
5. Analyzing the results to identify potential weaknesses.

The evaluation pipeline is maintained separately from the backend to keep testing and application execution concerns independent.

## Sample Data

The repository includes a synthetic sample lease used during development and RAGAS testing.

It provides a reproducible document for experimenting with contract ingestion and question answering.

**Important:** Cloning the repository does not automatically populate PostgreSQL with the sample contract or its embeddings. The document must be uploaded and processed in the new environment before running the evaluation pipeline.

## Security and Configuration

This repository uses environment-based configuration for sensitive values.

Before running the application:

- Provide your own Gemini API key.
- Configure your own database credentials.
- Keep real `.env` files out of Git.
- Do not commit private uploaded contracts.
- Do not publish local virtual environments, dependency folders, or raw evaluation outputs.

Use the provided `.env.example` files as configuration templates where available.

## Future Improvements

Potential directions for further development include:

- Improving retrieval relevance and answer accuracy.
- Expanding the evaluation dataset and test scenarios.
- Improving handling of complex and lengthy contracts.
- Enhancing response traceability and source references.
- Extending the mobile user experience.
- Strengthening automated testing and continuous integration.

## Project Purpose

Contract QA brings together backend engineering, mobile development, generative AI, vector databases, and software quality evaluation in one integrated project.

It explores how Retrieval-Augmented Generation can be applied to a practical document-understanding problem, while emphasizing the importance of evaluating the quality of AI-generated responses.

---

<p align="center">
  <strong>Contract QA</strong><br/>
  Making contract information easier to access, query, and understand.
</p>

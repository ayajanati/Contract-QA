

\# Contract QA



An AI-powered contract question-answering application

that uses Retrieval-Augmented Generation (RAG) to help

users query and understand contract documents.



\## Project Overview



Contract QA allows users to upload contract documents,

ask questions about their contents, and receive

context-grounded answers.



The project combines a Spring Boot backend, an Expo

mobile application, and a Python evaluation pipeline.



\## Architecture



\- Backend: Spring Boot, Java 21, Spring AI

\- AI: Google Gemini

\- Database: PostgreSQL with pgvector

\- Mobile: React Native, Expo, TypeScript

\- Evaluation: Python, RAGAS



\## Project Structure



\- backend/: Spring Boot API and RAG implementation

\- mobile/: React Native mobile application

\- contractqa-evaluation/: RAGAS evaluation pipeline

\- docs/: Project documentation



\## Main Features



\- Contract PDF upload and management

\- Contract question answering

\- Retrieval-Augmented Generation

\- Context-based answers

\- RAG system evaluation using RAGAS



\## Requirements



\- Java 21

\- Maven

\- PostgreSQL with pgvector

\- Node.js and npm

\- Python

\- Google Gemini API key



\## Backend Setup



1\. Create and configure the PostgreSQL database.

2\. Configure the required environment variables.

3\. Run the Spring Boot application.



\## Mobile Setup



1\. Navigate to the mobile directory.

2\. Install dependencies using npm install.

3\. Configure the backend API URL.

4\. Start the Expo application.



\## RAGAS Evaluation



1\. Navigate to contractqa-evaluation.

2\. Create and activate a Python virtual environment.

3\. Install dependencies.

4\. Configure the environment variables.

5\. Make sure the backend and database are running.

6\. Ensure the sample contract has been uploaded and

&#x20;  indexed in the database.

7\. Run the evaluation script.



\## Sample Contract



The repository includes a synthetic sample lease used

for development and RAG evaluation.



It does not contain real personal information.



\## Security



Never commit API keys, passwords, local environment

files, or private uploaded contracts.




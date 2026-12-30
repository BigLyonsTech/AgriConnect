import React from 'react';
import ReactDOM from 'react-dom/client';
import App from './App.jsx';
import { wakeBackend } from './api/wakeBackend';
import ErrorBoundary from './components/ErrorBoundary.jsx';
import './styles/theme.css';
import './styles/farm.css';

// Start early, so the backend may be up before the visitor needs it.
wakeBackend();

ReactDOM.createRoot(document.getElementById('root')).render(
  <React.StrictMode>
    <ErrorBoundary>
      <App />
    </ErrorBoundary>
  </React.StrictMode>
);

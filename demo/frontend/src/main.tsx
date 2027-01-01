import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import { I18n } from './shared/i18n';
import { AuthProvider } from './shared/auth';
import { Layout } from './app/Layout';
import './style.css';
createRoot(document.getElementById('root')!).render(<I18n><BrowserRouter><AuthProvider><Layout/></AuthProvider></BrowserRouter></I18n>);

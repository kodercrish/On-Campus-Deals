import { Outlet, useLocation } from 'react-router-dom';
import { ChatSocketProvider } from '../features/chat/ChatSocketProvider';
import { NewMessageToasts } from '../features/chat/NewMessageToasts';
import { ErrorBoundary } from '../shared/components/ErrorBoundary';
import { NavBar } from './NavBar';

// Set when the image is built (the git commit). It lets you check that a new deploy is live.
const VERSION = import.meta.env.VITE_APP_VERSION ?? 'dev';

/** What every signed-in page sits in: the nav bar, the live chat connection, a footer. */
export function AppShell() {
  const location = useLocation();
  return (
    <ChatSocketProvider>
      <NavBar />
      <NewMessageToasts />
      <main className="content">
        {/* The key resets the boundary, so leaving a crashed page works. */}
        <ErrorBoundary key={location.pathname}>
          <Outlet />
        </ErrorBoundary>
      </main>
      <button type="button" className="back-to-top" onClick={() => window.scrollTo({ top: 0, behavior: 'smooth' })}>
        Back to top
      </button>
      <footer className="footer">OnCampus Deals · buy and sell on your campus · version {VERSION}</footer>
    </ChatSocketProvider>
  );
}

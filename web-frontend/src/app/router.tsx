import { Link, Route, Routes } from 'react-router-dom';
import { LoginPage } from '../features/auth/LoginPage';
import { ProtectedRoute } from '../features/auth/ProtectedRoute';
import { BrowsePage } from '../features/browse/BrowsePage';
import { ListingDetailsPage } from '../features/browse/ListingDetailsPage';
import { ChatPage } from '../features/chat/ChatPage';
import { ChatPlaceholder } from '../features/chat/ChatPlaceholder';
import { MyChatsPage } from '../features/chat/MyChatsPage';
import { CreateListingPage } from '../features/listings/CreateListingPage';
import { EditListingPage } from '../features/listings/EditListingPage';
import { MyListingsPage } from '../features/listings/MyListingsPage';
import { EmptyState } from '../shared/components/EmptyState';
import { AppShell } from './AppShell';

/** The screens and their addresses. Everything except /login needs a signed-in user. */
export function AppRoutes() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route element={<ProtectedRoute />}>
        <Route element={<AppShell />}>
          <Route path="/" element={<BrowsePage />} />
          <Route path="/listings/:id" element={<ListingDetailsPage />} />
          <Route path="/sell" element={<CreateListingPage />} />
          <Route path="/listings/:id/edit" element={<EditListingPage />} />
          <Route path="/my-listings" element={<MyListingsPage />} />
          <Route path="/chats" element={<MyChatsPage />}>
            <Route index element={<ChatPlaceholder />} />
            <Route path=":chatId" element={<ChatPage />} />
          </Route>
          <Route
            path="*"
            element={
              <EmptyState title="Page not found">
                <Link to="/">Back to the listings</Link>
              </EmptyState>
            }
          />
        </Route>
      </Route>
    </Routes>
  );
}

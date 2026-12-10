import { ApiError, friendlyMessage } from '../../lib/ApiError';
import { Button } from './Button';

interface ErrorMessageProps {
  error: unknown;
  onRetry?: () => void;
}

export function ErrorMessage({ error, onRetry }: ErrorMessageProps) {
  const requestId = error instanceof ApiError ? error.requestId : null;
  return (
    <div className="error-message" role="alert">
      <p>{friendlyMessage(error)}</p>
      {requestId && <p className="muted small">Reference: {requestId}</p>}
      {onRetry && (
        <Button onClick={onRetry} variant="secondary">
          Try again
        </Button>
      )}
    </div>
  );
}

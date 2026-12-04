import React, { type ErrorInfo, type PropsWithChildren } from 'react';
import { ErrorFallback } from './ui/ErrorFallback';

interface ErrorBoundaryState {
  hasError: boolean;
  error: Error | null;
}

interface ErrorBoundaryProps extends PropsWithChildren {
  title?: string;
  onError?: (error: Error, errorInfo: ErrorInfo) => void;
}

/**
 * Классовый ErrorBoundary для React 18.
 *
 * Почему не react-error-boundary:
 * - React 18 полностью поддерживает классы с getDerivedStateFromError
 * - Нулевая новая зависимость (библиотека ~2 KB gzipped)
 * - Полный контроль над fallback-UI и логированием
 * - Нет разницы в покрытии edge-кейсов для нашего стека
 */
export class ErrorBoundary extends React.Component<ErrorBoundaryProps, ErrorBoundaryState> {
  constructor(props: ErrorBoundaryProps) {
    super(props);
    this.state = { hasError: false, error: null };
  }

  static getDerivedStateFromError(error: Error): ErrorBoundaryState {
    return { hasError: true, error };
  }

  componentDidCatch(error: Error, errorInfo: ErrorInfo): void {
    console.error('[ErrorBoundary]', this.props.title ?? 'Unnamed boundary', ':', error);
    console.error('[ErrorBoundary] Component stack:', errorInfo.componentStack);
    this.props.onError?.(error, errorInfo);
  }

  resetError = (): void => {
    this.setState({ hasError: false, error: null });
  };

  render(): React.ReactNode {
    if (this.state.hasError && this.state.error) {
      return (
        <ErrorFallback
          error={this.state.error}
          resetError={this.resetError}
          title={this.props.title}
        />
      );
    }

    return this.props.children;
  }
}

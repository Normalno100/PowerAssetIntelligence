import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { ErrorBoundary } from './ErrorBoundary';
import { ErrorFallback } from './ui/ErrorFallback';

// --- helpers ---

/** Компонент, который сразу кидает ошибку при рендере */
function BombComponent({ immediate = true }: { immediate?: boolean }) {
  if (immediate) {
    throw new Error('BOOM — синхронный краш');
  }
  return null;
}

/** Компонент, который кидает ошибку при клике */
function ClickBombComponent() {
  const [crash, setCrash] = useState(false);
  if (crash) {
    throw new Error('BOOM — краш по клику');
  }
  return <button onClick={() => setCrash(true)}>Сделать плохо</button>;
}

import { useState } from 'react';

// --- ErrorFallback ---

describe('ErrorFallback', () => {
  it('отображает сообщение об ошибке', () => {
    const error = new Error('Тестовая ошибка');
    render(<ErrorFallback error={error} resetError={vi.fn()} />);
    expect(screen.getByText('Тестовая ошибка')).toBeInTheDocument();
  });

  it('отображает кастомный заголовок', () => {
    render(<ErrorFallback error={new Error('x')} resetError={vi.fn()} title="Кастомный заголовок" />);
    expect(screen.getByText('Кастомный заголовок')).toBeInTheDocument();
  });

  it('вызывает resetError при клике на кнопку', () => {
    const resetMock = vi.fn();
    render(<ErrorFallback error={new Error('x')} resetError={resetMock} />);
    fireEvent.click(screen.getByText('Обновить'));
    expect(resetMock).toHaveBeenCalledTimes(1);
  });

  it('показывает stack trace при раскрытии details', () => {
    const error = new Error('stack test');
    render(<ErrorFallback error={error} resetError={vi.fn()} />);
    // details изначально свёрнут
    const details = screen.getByRole('group');
    expect(details).not.toContainHTML('<summary open');

    fireEvent.click(screen.getByText('Показать детали'));
    // после клика stack должен быть виден
    expect(screen.getByText(/Error: stack test/)).toBeInTheDocument();
  });
});

// --- ErrorBoundary ---

describe('ErrorBoundary', () => {
  it('ловит синхронный краш дочернего компонента', async () => {
    render(
      <ErrorBoundary title="Тестовый boundary">
        <BombComponent />
      </ErrorBoundary>
    );
    expect(screen.getByText('Тестовый boundary')).toBeInTheDocument();
    expect(screen.getByText('BOOM — синхронный краш')).toBeInTheDocument();
    expect(screen.getByText('Обновить')).toBeInTheDocument();
  });

  it('ловит асинхронный краш (по клику)', async () => {
    render(
      <ErrorBoundary title="Click bomb boundary">
        <ClickBombComponent />
      </ErrorBoundary>
    );
    // Сначала正常ный UI
    expect(screen.getByText('Сделать плохо')).toBeInTheDocument();
    // Крашим
    fireEvent.click(screen.getByText('Сделать плохо'));
    await waitFor(() => {
      expect(screen.getByText('Click bomb boundary')).toBeInTheDocument();
    });
    expect(screen.getByText('BOOM — краш по клику')).toBeInTheDocument();
  });

  it('resetError восстанавливает UI после краша', async () => {
    function RecoverableComponent() {
      const [crash, setCrash] = useState(false);
      if (crash) throw new Error('Recoverable crash');
      return <button onClick={() => setCrash(true)}>Crash</button>;
    }

    render(
      <ErrorBoundary>
        <RecoverableComponent />
      </ErrorBoundary>
    );

    // Крашим
    fireEvent.click(screen.getByText('Crash'));
    await waitFor(() => {
      expect(screen.getByText('Recoverable crash')).toBeInTheDocument();
    });

    // Восстанавливаем
    fireEvent.click(screen.getByText('Обновить'));

    // Компонент снова рендерится
    expect(screen.getByText('Crash')).toBeInTheDocument();
  });

  it('НЕ ловит ошибки извне — краш компонента не убивает родителя', async () => {
    /** Компонент, который крашится, и его обёрнут другой компонент */
    function ParentWithSiblings() {
      return (
        <div>
          <p className="sibling">Я не должен пострадать</p>
          <ErrorBoundary title="Isolated boundary">
            <BombComponent />
          </ErrorBoundary>
        </div>
      );
    }

    render(<ParentWithSiblings />);

    // Сibling-элемент должен быть на месте
    expect(screen.getByText('Я не должен пострадать')).toBeInTheDocument();
    // Fallback должен появиться
    expect(screen.getByText('Isolated boundary')).toBeInTheDocument();
  });

  it('вызывает onError callback', async () => {
    const onError = vi.fn();

    render(
      <ErrorBoundary title="Callback test" onError={onError}>
        <BombComponent />
      </ErrorBoundary>
    );

    await waitFor(() => {
      expect(onError).toHaveBeenCalledTimes(1);
    });

    const [error, errorInfo] = onError.mock.calls[0];
    expect(error.message).toBe('BOOM — синхронный краш');
    expect(errorInfo).toHaveProperty('componentStack');
  });
});

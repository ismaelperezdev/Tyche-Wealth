import { useEffect, useRef, type ReactNode } from "react";
import "./auth-action.css";

interface AuthActionLayoutProps {
  title: string;
  description: string;
  children: ReactNode;
}

export default function AuthActionLayout({
  title,
  description,
  children,
}: AuthActionLayoutProps) {
  const titleRef = useRef<HTMLHeadingElement>(null);
  useEffect(() => titleRef.current?.focus(), []);

  return (
    <main className="auth-action-page">
      <section className="auth-action-column" aria-labelledby="auth-action-title">
        <a className="auth-action-brand" href="/" aria-label="Tyche Wealth home">
          <img src="/tyche-wealth-logo.png" alt="" />
          <span>TYCHE <i aria-hidden="true">/</i> WEALTH</span>
        </a>
        <div className="auth-action-card">
          <header className="auth-action-heading">
            <h1 id="auth-action-title" ref={titleRef} tabIndex={-1}>{title}</h1>
            <p>{description}</p>
          </header>
          {children}
        </div>
      </section>
    </main>
  );
}

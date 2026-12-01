import { FormEvent, useEffect, useState } from "react";
import {
  AuthProviders,
  getProfile,
  getProviders,
  initializeCsrf,
  login,
  logout,
  Profile,
  register,
  updateProfile,
} from "./lib/api";

type AuthMode = "login" | "register";

function App() {
  const [profile, setProfile] = useState<Profile | null>(null);
  const [providers, setProviders] = useState<AuthProviders>({ google: false, github: false });
  const [mode, setMode] = useState<AuthMode>("register");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    const start = async () => {
      try {
        await initializeCsrf();
        const [account, availableProviders] = await Promise.all([getProfile(), getProviders()]);
        setProfile(account);
        setProviders(availableProviders);
      } catch (reason) {
        setError(reason instanceof Error ? reason.message : "The service is temporarily unavailable.");
      } finally {
        setLoading(false);
      }
    };
    void start();

    if (new URLSearchParams(window.location.search).has("authError")) {
      setError("Sign-in could not be completed. Check the provider setup and try again.");
      window.history.replaceState({}, "", window.location.pathname);
    }
  }, []);

  async function handleAuth(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError("");
    setNotice("");
    setBusy(true);
    const form = new FormData(event.currentTarget);
    const email = String(form.get("email") ?? "");
    const password = String(form.get("password") ?? "");
    try {
      if (mode === "register") {
        await register({
          email,
          password,
          displayName: String(form.get("displayName") ?? ""),
        });
        setMode("login");
        setNotice("Account created. Sign in to open your private dashboard.");
        return;
      }
      await login(email, password);
      setProfile(await getProfile());
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Sign-in failed.");
    } finally {
      setBusy(false);
    }
  }

  async function handleSaveProfile(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!profile) return;
    setError("");
    setNotice("");
    setBusy(true);
    const form = new FormData(event.currentTarget);
    try {
      const saved = await updateProfile({
        displayName: String(form.get("displayName") ?? ""),
        bio: String(form.get("bio") ?? ""),
      });
      setProfile(saved);
      setNotice("Your profile has been saved.");
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't save your profile.");
    } finally {
      setBusy(false);
    }
  }

  async function handleLogout() {
    setError("");
    try {
      await logout();
      setProfile(null);
      setMode("login");
      setNotice("You have signed out.");
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't sign out.");
    }
  }

  if (loading) {
    return (
      <main className="grid min-h-screen place-items-center bg-paper text-sm text-moss">
        Loading your workspace…
      </main>
    );
  }

  if (profile) {
    return (
      <main className="min-h-screen bg-paper">
        <header className="mx-auto flex max-w-7xl items-center justify-between px-6 py-6 lg:px-10">
          <a className="flex items-center gap-3 font-semibold tracking-tight text-ink" href="/">
            <span className="grid h-9 w-9 place-items-center rounded-xl bg-moss text-lime">L</span>
            LabVerse <span className="font-normal text-moss">AI</span>
          </a>
          <button className="text-sm font-medium text-moss hover:text-ink" onClick={handleLogout}>
            Sign out
          </button>
        </header>

        <section className="mx-auto grid max-w-7xl gap-10 px-6 pb-16 pt-8 lg:grid-cols-[1.3fr_0.7fr] lg:px-10">
          <div>
            <p className="text-xs font-semibold uppercase tracking-[0.2em] text-moss">Your workspace</p>
            <h1 className="mt-4 max-w-2xl text-4xl font-semibold tracking-tight text-ink sm:text-5xl">
              Good to have you here, {profile.displayName}.
            </h1>
            <div className="mt-10 rounded-3xl border border-[#e2e8e1] bg-white p-8 shadow-card">
              <div className="flex items-start justify-between gap-6">
                <div>
                  <h2 className="text-xl font-semibold text-ink">A clear place to begin</h2>
                  <p className="mt-2 max-w-lg text-sm leading-6 text-slate-600">
                    Your account is ready. Experiment management and AI workflows will arrive in a later phase.
                  </p>
                </div>
                <span className="hidden rounded-full bg-lime/50 px-3 py-1 text-xs font-medium text-moss sm:block">
                  Phase 1
                </span>
              </div>
              <div className="mt-8 rounded-2xl bg-paper p-6">
                <p className="text-sm font-medium text-ink">Workspace overview</p>
                <p className="mt-2 text-sm text-slate-500">No experiments yet.</p>
              </div>
            </div>
          </div>

          <aside className="h-fit rounded-3xl border border-[#e2e8e1] bg-white p-7 shadow-card">
            <p className="text-xs font-semibold uppercase tracking-[0.18em] text-moss">Account settings</p>
            <form className="mt-6 space-y-5" onSubmit={handleSaveProfile}>
              <label className="field-label">
                Display name
                <input
                  className="field-input"
                  defaultValue={profile.displayName}
                  maxLength={80}
                  name="displayName"
                  required
                />
              </label>
              <label className="field-label">
                Email
                <input className="field-input bg-slate-50 text-slate-500" readOnly value={profile.email} />
              </label>
              <label className="field-label">
                About you
                <textarea
                  className="field-input min-h-28 resize-y"
                  defaultValue={profile.bio}
                  maxLength={280}
                  name="bio"
                  placeholder="A little about your work (optional)"
                />
              </label>
              <button className="button-primary w-full" disabled={busy} type="submit">
                {busy ? "Saving…" : "Save changes"}
              </button>
            </form>
          </aside>
        </section>
        <Feedback error={error} notice={notice} />
      </main>
    );
  }

  return (
    <main className="min-h-screen overflow-hidden bg-paper">
      <header className="relative z-10 mx-auto flex max-w-7xl items-center justify-between px-6 py-6 lg:px-10">
        <a className="flex items-center gap-3 font-semibold tracking-tight text-ink" href="/">
          <span className="grid h-9 w-9 place-items-center rounded-xl bg-moss text-lime">L</span>
          LabVerse <span className="font-normal text-moss">AI</span>
        </a>
        <button
          className="rounded-full border border-[#d6dfd6] px-5 py-2.5 text-sm font-medium text-ink transition hover:bg-white"
          onClick={() => {
            setMode("login");
            document.getElementById("account")?.scrollIntoView({ behavior: "smooth" });
          }}
        >
          Sign in
        </button>
      </header>

      <section className="relative mx-auto grid max-w-7xl gap-14 px-6 pb-20 pt-10 lg:grid-cols-[1.05fr_0.95fr] lg:items-center lg:px-10 lg:pb-28 lg:pt-14">
        <div className="absolute -left-48 top-0 h-96 w-96 rounded-full bg-[#e6edda] blur-3xl" />
        <div className="relative">
          <p className="inline-flex items-center gap-2 rounded-full border border-[#d8e2d5] bg-white/70 px-4 py-2 text-xs font-medium text-moss">
            <span className="h-2 w-2 rounded-full bg-[#89a95d]" />
            A new home for thoughtful research
          </p>
          <h1 className="mt-7 max-w-2xl text-5xl font-semibold leading-[1.06] tracking-[-0.045em] text-ink sm:text-6xl lg:text-7xl">
            Make room for
            <span className="block font-serif italic font-normal text-moss">what comes next.</span>
          </h1>
          <p className="mt-6 max-w-xl text-base leading-7 text-slate-600 sm:text-lg">
            LabVerse AI is taking shape as a considered workspace for lab teams. Start with a secure account; more research tools are coming in later phases.
          </p>
          <a
            className="button-primary mt-8 inline-flex"
            href="#account"
            onClick={() => setMode("register")}
          >
            Create your account <span aria-hidden="true">→</span>
          </a>
          <div className="mt-12 flex items-center gap-4 border-t border-[#dce4da] pt-6 text-sm text-slate-500">
            <span className="font-medium text-ink">A thoughtful foundation</span>
            <span className="h-1 w-1 rounded-full bg-slate-400" />
            <span>Private by default</span>
          </div>
        </div>

        <div className="relative mx-auto w-full max-w-xl">
          <div className="absolute -right-7 -top-8 h-32 w-32 rounded-full border border-[#c7d6bd]" />
          <div className="relative rounded-[2rem] border border-white/80 bg-white/75 p-4 shadow-card backdrop-blur">
            <div className="rounded-[1.5rem] bg-[#19392d] p-7 text-white sm:p-9">
              <div className="flex items-center justify-between">
                <span className="text-sm font-medium tracking-wide text-white/80">LABVERSE / 001</span>
                <span className="rounded-full border border-white/20 px-3 py-1 text-[10px] uppercase tracking-[0.16em] text-lime">The beginning</span>
              </div>
              <div className="mt-14">
                <p className="text-sm text-white/55">A workspace for</p>
                <p className="mt-2 text-3xl font-medium tracking-tight sm:text-4xl">careful work.</p>
              </div>
              <div className="mt-10 grid grid-cols-2 gap-3">
                <div className="rounded-2xl bg-white/[0.08] p-4">
                  <p className="text-xs text-white/55">Today</p>
                  <p className="mt-2 text-sm font-medium">Set up your profile</p>
                </div>
                <div className="rounded-2xl bg-white/[0.08] p-4">
                  <p className="text-xs text-white/55">Next</p>
                  <p className="mt-2 text-sm font-medium">More tools, in time</p>
                </div>
              </div>
              <div className="mt-3 flex items-center gap-3 rounded-2xl bg-lime p-4 text-ink">
                <span className="grid h-9 w-9 place-items-center rounded-xl bg-ink/10">✳</span>
                <div>
                  <p className="text-sm font-semibold">Your work, your space</p>
                  <p className="mt-0.5 text-xs text-ink/65">Private account workspace</p>
                </div>
              </div>
            </div>
            <p className="px-3 pb-2 pt-4 text-center text-xs text-slate-500">
              A simple first step. No simulated results or promises.
            </p>
          </div>
        </div>
      </section>

      <section id="account" className="relative border-t border-[#e1e8df] bg-white/70 py-16 sm:py-20">
        <div className="mx-auto grid max-w-7xl gap-12 px-6 lg:grid-cols-[0.8fr_1.2fr] lg:px-10">
          <div>
            <p className="text-xs font-semibold uppercase tracking-[0.2em] text-moss">Get started</p>
            <h2 className="mt-4 text-3xl font-semibold tracking-tight text-ink">
              {mode === "register" ? "A space of your own." : "Welcome back."}
            </h2>
            <p className="mt-3 max-w-sm text-sm leading-6 text-slate-600">
              {mode === "register"
                ? "Create your account to access your private profile and workspace."
                : "Sign in to return to your private workspace."}
            </p>
          </div>
          <div className="mx-auto w-full max-w-lg rounded-3xl border border-[#e2e8e1] bg-white p-6 shadow-card sm:p-8">
            <div className="mb-6 grid grid-cols-2 rounded-xl bg-paper p-1">
              <button
                className={`rounded-lg py-2.5 text-sm font-medium ${mode === "register" ? "bg-white text-ink shadow-sm" : "text-slate-500"}`}
                onClick={() => {
                  setMode("register");
                  setError("");
                  setNotice("");
                }}
                type="button"
              >
                Create account
              </button>
              <button
                className={`rounded-lg py-2.5 text-sm font-medium ${mode === "login" ? "bg-white text-ink shadow-sm" : "text-slate-500"}`}
                onClick={() => {
                  setMode("login");
                  setError("");
                  setNotice("");
                }}
                type="button"
              >
                Sign in
              </button>
            </div>

            {providers.google || providers.github ? (
              <>
                <div className="space-y-3">
                  {providers.google && <OAuthButton provider="google" label="Continue with Google" />}
                  {providers.github && <OAuthButton provider="github" label="Continue with GitHub" />}
                </div>
                <div className="my-6 flex items-center gap-4 text-xs text-slate-400">
                  <span className="h-px flex-1 bg-slate-200" />or with email<span className="h-px flex-1 bg-slate-200" />
                </div>
              </>
            ) : null}

            <form className="space-y-4" onSubmit={handleAuth}>
              {mode === "register" && (
                <label className="field-label">
                  Your name
                  <input
                    autoComplete="name"
                    className="field-input"
                    maxLength={80}
                    name="displayName"
                    placeholder="How should we address you?"
                    required
                  />
                </label>
              )}
              <label className="field-label">
                Email address
                <input
                  autoComplete="email"
                  className="field-input"
                  name="email"
                  placeholder="you@lab.org"
                  required
                  type="email"
                />
              </label>
              <label className="field-label">
                Password
                <input
                  autoComplete={mode === "register" ? "new-password" : "current-password"}
                  className="field-input"
                  maxLength={mode === "register" ? 72 : undefined}
                  minLength={mode === "register" ? 12 : undefined}
                  name="password"
                  placeholder={mode === "register" ? "At least 12 characters, max 72 bytes" : "Your password"}
                  required
                  type="password"
                />
              </label>
              <button className="button-primary w-full justify-center" disabled={busy} type="submit">
                {busy ? "Please wait…" : mode === "register" ? "Create account" : "Sign in"}
              </button>
            </form>
            <p className="mt-4 text-center text-xs leading-5 text-slate-500">
              Passwords are stored as one-way hashes. Email verification and recovery are not available yet.
            </p>
          </div>
        </div>
      </section>
      <Feedback error={error} notice={notice} />
      <footer className="mx-auto flex max-w-7xl items-center justify-between px-6 py-6 text-xs text-slate-500 lg:px-10">
        <span>LabVerse AI</span>
        <span>Built one careful phase at a time.</span>
      </footer>
    </main>
  );
}

function OAuthButton({ provider, label }: { provider: "google" | "github"; label: string }) {
  return (
    <a
      className="flex w-full items-center justify-center gap-3 rounded-xl border border-slate-200 px-4 py-3 text-sm font-medium text-ink transition hover:bg-paper"
      href={`/oauth2/authorization/${provider}`}
    >
      <span className="grid h-5 w-5 place-items-center rounded-full bg-paper text-xs font-semibold uppercase">
        {provider === "google" ? "G" : "GH"}
      </span>
      {label}
    </a>
  );
}

function Feedback({ error, notice }: { error: string; notice: string }) {
  if (!error && !notice) return null;
  return (
    <div aria-live="polite" className="fixed bottom-5 left-1/2 z-20 w-[min(90vw,32rem)] -translate-x-1/2">
      {error ? (
        <p className="rounded-xl border border-red-200 bg-white px-4 py-3 text-sm text-red-700 shadow-card">
          {error}
        </p>
      ) : (
        <p className="rounded-xl border border-[#cadcc5] bg-white px-4 py-3 text-sm text-moss shadow-card">
          {notice}
        </p>
      )}
    </div>
  );
}

export default App;

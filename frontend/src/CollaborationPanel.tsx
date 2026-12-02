import { FormEvent, useEffect, useState } from "react";
import {
  addProjectComment,
  acceptCollaborationInvitation,
  changeCollaboratorRole,
  CollaborationInvitation,
  declineCollaborationInvitation,
  deleteProjectComment,
  inviteCollaborator,
  listIncomingInvitations,
  listProjectComments,
  listProjectInvitations,
  listProjectMembers,
  ProjectComment,
  ProjectMember,
  ProjectRole,
  removeCollaborator,
  revokeCollaborationInvitation,
} from "./lib/api";

type ProjectPanelProps = {
  projectId: string;
  projectTitle: string;
  role: ProjectRole;
  archived: boolean;
  currentUserEmail: string;
  onClose: () => void;
};

const collaboratorRoles: Exclude<ProjectRole, "OWNER">[] = [
  "ADMIN",
  "EDITOR",
  "EXPERIMENT_RUNNER",
  "REVIEWER",
  "VIEWER",
];

const roleLabels: Record<ProjectRole, string> = {
  OWNER: "Owner",
  ADMIN: "Admin",
  EDITOR: "Editor",
  EXPERIMENT_RUNNER: "Experiment runner",
  REVIEWER: "Reviewer",
  VIEWER: "Viewer",
};

export function ProjectCollaborationPanel({
  projectId,
  projectTitle,
  role,
  archived,
  currentUserEmail,
  onClose,
}: ProjectPanelProps) {
  const [members, setMembers] = useState<ProjectMember[]>([]);
  const [invitations, setInvitations] = useState<CollaborationInvitation[]>([]);
  const [comments, setComments] = useState<ProjectComment[]>([]);
  const [email, setEmail] = useState("");
  const [inviteRole, setInviteRole] = useState<Exclude<ProjectRole, "OWNER">>("EDITOR");
  const [comment, setComment] = useState("");
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [liveStatus, setLiveStatus] = useState("Connecting to live updates…");
  const canManage = !archived && (role === "OWNER" || role === "ADMIN");
  const canComment = role !== "VIEWER";

  async function refresh() {
    const [nextMembers, nextComments, nextInvitations] = await Promise.all([
      listProjectMembers(projectId),
      listProjectComments(projectId),
      canManage ? listProjectInvitations(projectId) : Promise.resolve([]),
    ]);
    setMembers(nextMembers);
    setComments(nextComments);
    setInvitations(nextInvitations);
  }

  useEffect(() => {
    let active = true;
    setLoading(true);
    Promise.all([
      listProjectMembers(projectId),
      listProjectComments(projectId),
      canManage ? listProjectInvitations(projectId) : Promise.resolve([]),
    ])
      .then(([nextMembers, nextComments, nextInvitations]) => {
        if (!active) return;
        setMembers(nextMembers);
        setComments(nextComments);
        setInvitations(nextInvitations);
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : "Couldn't load collaboration details.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [projectId, canManage]);

  useEffect(() => {
    const protocol = window.location.protocol === "https:" ? "wss:" : "ws:";
    const socket = new WebSocket(`${protocol}//${window.location.host}/ws`);
    socket.addEventListener("open", () => {
      setLiveStatus("Live updates connected");
      socket.send(JSON.stringify({ action: "subscribe", projectId }));
    });
    socket.addEventListener("message", (event) => {
      try {
        const update = JSON.parse(String(event.data)) as { type?: string };
        if (update.type === "error") {
          setLiveStatus("Live updates unavailable");
        } else if (update.type?.startsWith("comment.") || update.type?.startsWith("collaboration.")) {
          void refresh().catch((reason: unknown) => {
            setError(reason instanceof Error ? reason.message : "Couldn't refresh live collaboration updates.");
          });
        }
      } catch {
        setLiveStatus("Received an invalid live update");
      }
    });
    socket.addEventListener("error", () => setLiveStatus("Live updates unavailable"));
    socket.addEventListener("close", () => setLiveStatus("Live updates disconnected"));
    return () => socket.close();
  }, [projectId]);

  async function handleInvite(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      await inviteCollaborator(projectId, { email, role: inviteRole });
      setEmail("");
      await refresh();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't invite that account.");
    } finally {
      setBusy(false);
    }
  }

  async function handleComment(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      await addProjectComment(projectId, comment);
      setComment("");
      await refresh();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't add your comment.");
    } finally {
      setBusy(false);
    }
  }

  async function runAction(action: () => Promise<unknown>) {
    setBusy(true);
    setError("");
    try {
      await action();
      await refresh();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't update collaboration.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="fixed inset-0 z-50 overflow-y-auto bg-ink/60 p-4" role="dialog" aria-modal="true" aria-label="Project collaboration">
      <section className="mx-auto my-6 max-w-4xl rounded-3xl bg-paper p-6 shadow-2xl sm:p-8">
        <div className="flex items-start justify-between gap-4">
          <div>
            <p className="text-xs font-semibold uppercase tracking-[0.18em] text-moss">Shared research workspace</p>
            <h2 className="mt-2 text-2xl font-semibold text-ink">{projectTitle}</h2>
            <p className="mt-1 text-sm text-slate-500">Your role: {roleLabels[role]}</p>
            <p className="mt-1 text-xs text-slate-400" aria-live="polite">{liveStatus}</p>
          </div>
          <button className="text-sm font-medium text-moss hover:text-ink" onClick={onClose} type="button">Close</button>
        </div>

        {error && <p className="mt-5 rounded-xl bg-red-50 px-4 py-3 text-sm text-red-700" role="alert">{error}</p>}
        {loading ? (
          <p className="py-12 text-center text-sm text-slate-500">Loading collaboration…</p>
        ) : (
          <div className="mt-6 grid gap-6 lg:grid-cols-2">
            <div className="space-y-6">
              <section className="rounded-2xl border border-[#e2e8e1] bg-white p-5">
                <h3 className="font-semibold text-ink">Collaborators</h3>
                <ul className="mt-4 divide-y divide-slate-100">
                  {members.map((member) => (
                    <li className="flex flex-wrap items-center justify-between gap-3 py-3 first:pt-0 last:pb-0" key={member.userId}>
                      <div>
                        <p className="font-medium text-ink">{member.displayName}</p>
                        <p className="text-sm text-slate-500">{member.email}</p>
                      </div>
                      <div className="flex items-center gap-2">
                        {canManage && member.role !== "OWNER" ? (
                          <>
                            <select
                              aria-label={`Role for ${member.displayName}`}
                              className="rounded-lg border border-slate-200 bg-white px-2 py-1 text-xs"
                              disabled={busy || (role !== "OWNER" && member.role === "ADMIN")}
                              onChange={(event) => {
                                const nextRole = event.target.value as Exclude<ProjectRole, "OWNER">;
                                void runAction(() => changeCollaboratorRole(projectId, member.userId, nextRole));
                              }}
                              value={member.role}
                            >
                              {collaboratorRoles
                                .filter((option) => role === "OWNER" || option !== "ADMIN")
                                .map((option) => <option key={option} value={option}>{roleLabels[option]}</option>)}
                            </select>
                            <button
                              className="text-xs text-red-700 hover:underline"
                              disabled={busy || (role !== "OWNER" && member.role === "ADMIN")}
                              onClick={() => void runAction(() => removeCollaborator(projectId, member.userId))}
                              type="button"
                            >
                              Remove
                            </button>
                          </>
                        ) : (
                          <span className="rounded-full bg-lime/40 px-2.5 py-1 text-xs font-medium text-moss">
                            {roleLabels[member.role]}
                          </span>
                        )}
                      </div>
                    </li>
                  ))}
                </ul>
              </section>

              {canManage && !archived && (
                <section className="rounded-2xl border border-[#e2e8e1] bg-white p-5">
                  <h3 className="font-semibold text-ink">Invite a collaborator</h3>
                  <p className="mt-1 text-sm text-slate-500">Invitations are delivered in-app to existing LabVerse accounts.</p>
                  <form className="mt-4 space-y-3" onSubmit={handleInvite}>
                    <label className="field-label">
                      Account email
                      <input className="field-input" type="email" required value={email} onChange={(event) => setEmail(event.target.value)} />
                    </label>
                    <label className="field-label">
                      Role
                      <select className="field-input" value={inviteRole} onChange={(event) => setInviteRole(event.target.value as Exclude<ProjectRole, "OWNER">)}>
                        {collaboratorRoles
                          .filter((option) => role === "OWNER" || option !== "ADMIN")
                          .map((option) => <option key={option} value={option}>{roleLabels[option]}</option>)}
                      </select>
                    </label>
                    <button className="button-primary" disabled={busy} type="submit">{busy ? "Sending…" : "Send invitation"}</button>
                  </form>
                  {invitations.length > 0 && (
                    <div className="mt-5 border-t border-slate-100 pt-4">
                      <h4 className="text-sm font-semibold text-ink">Pending invitations</h4>
                      <ul className="mt-2 space-y-2">
                        {invitations.map((invitation) => (
                          <li className="flex items-center justify-between gap-3 text-sm" key={invitation.id}>
                            <span className="text-slate-600">{invitation.inviteeEmail} · {roleLabels[invitation.role]}</span>
                            <button
                              className="text-xs text-red-700 hover:underline"
                              disabled={busy}
                              onClick={() => void runAction(() => revokeCollaborationInvitation(projectId, invitation.id))}
                              type="button"
                            >
                              Revoke
                            </button>
                          </li>
                        ))}
                      </ul>
                    </div>
                  )}
                </section>
              )}
            </div>

            <section className="flex min-h-[24rem] flex-col rounded-2xl border border-[#e2e8e1] bg-white p-5">
              <h3 className="font-semibold text-ink">Project comments</h3>
              <div className="mt-4 flex-1 space-y-3 overflow-y-auto">
                {comments.length === 0 ? (
                  <p className="rounded-xl bg-paper px-4 py-6 text-center text-sm text-slate-500">No comments yet.</p>
                ) : comments.map((item) => (
                  <article className="rounded-xl bg-paper p-3" key={item.id}>
                    <div className="flex items-start justify-between gap-3">
                      <p className="text-sm font-medium text-ink">{item.authorName}</p>
                      {(item.authorId === members.find((member) => member.email === currentUserEmail)?.userId || role === "OWNER" || role === "ADMIN") && (
                        <button
                          className="text-xs text-red-700 hover:underline"
                          disabled={busy}
                          onClick={() => void runAction(() => deleteProjectComment(projectId, item.id))}
                          type="button"
                        >
                          Delete
                        </button>
                      )}
                    </div>
                    <p className="mt-1 whitespace-pre-wrap text-sm text-slate-700">{item.body}</p>
                    <time className="mt-2 block text-xs text-slate-400" dateTime={item.createdAt}>
                      {new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" }).format(new Date(item.createdAt))}
                    </time>
                  </article>
                ))}
              </div>
              {!archived && canComment && (
                <form className="mt-4 border-t border-slate-100 pt-4" onSubmit={handleComment}>
                  <label className="field-label">
                    Add a comment
                    <textarea className="field-input min-h-20" maxLength={4000} value={comment} onChange={(event) => setComment(event.target.value)} required />
                  </label>
                  <button className="button-primary mt-3" disabled={busy || !comment.trim()} type="submit">Comment</button>
                </form>
              )}
            </section>
          </div>
        )}
      </section>
    </div>
  );
}

type InboxProps = {
  onAccepted: () => void;
};

export function CollaborationInbox({ onAccepted }: InboxProps) {
  const [invitations, setInvitations] = useState<CollaborationInvitation[]>([]);
  const [error, setError] = useState("");
  const [busyId, setBusyId] = useState("");

  async function refresh() {
    try {
      setInvitations(await listIncomingInvitations());
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't load invitations.");
    }
  }

  useEffect(() => {
    void refresh();
  }, []);

  async function respond(invitationId: string, accept: boolean) {
    setBusyId(invitationId);
    setError("");
    try {
      if (accept) {
        await acceptCollaborationInvitation(invitationId);
        onAccepted();
      } else {
        await declineCollaborationInvitation(invitationId);
      }
      await refresh();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't respond to the invitation.");
    } finally {
      setBusyId("");
    }
  }

  if (invitations.length === 0 && !error) return null;

  return (
    <section className="mb-6 rounded-2xl border border-[#e2e8e1] bg-white p-5 shadow-card">
      <h2 className="font-semibold text-ink">Collaboration invitations</h2>
      {error && <p className="mt-3 text-sm text-red-700" role="alert">{error}</p>}
      <ul className="mt-3 divide-y divide-slate-100">
        {invitations.map((invitation) => (
          <li className="flex flex-wrap items-center justify-between gap-3 py-3 first:pt-0 last:pb-0" key={invitation.id}>
            <p className="text-sm text-slate-700">
              <strong>{invitation.inviterName}</strong> invited you to <strong>{invitation.projectTitle}</strong> as {roleLabels[invitation.role]}.
            </p>
            <div className="flex gap-2">
              <button className="button-primary" disabled={busyId === invitation.id} onClick={() => void respond(invitation.id, true)} type="button">Accept</button>
              <button className="rounded-xl border border-slate-200 px-3 py-2 text-sm" disabled={busyId === invitation.id} onClick={() => void respond(invitation.id, false)} type="button">Decline</button>
            </div>
          </li>
        ))}
      </ul>
    </section>
  );
}

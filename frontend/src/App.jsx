import { useCallback, useEffect, useRef, useState } from 'react';
import { Client } from '@stomp/stompjs';
import { api } from './api.js';

const STATUSES = [
  { key: 'TODO', label: 'To Do' },
  { key: 'IN_PROGRESS', label: 'In Progress' },
  { key: 'DONE', label: 'Done' },
];

export default function App() {
  const [user, setUser] = useState(() => {
    try { return JSON.parse(localStorage.getItem('user')); } catch { return null; }
  });
  const [projects, setProjects] = useState([]);
  const [selected, setSelected] = useState(null); // selected project object
  const [tasks, setTasks] = useState([]);
  const [users, setUsers] = useState([]);
  const [error, setError] = useState('');
  const [toast, setToast] = useState('');

  const [authMode, setAuthMode] = useState('login');
  const [authForm, setAuthForm] = useState({ name: '', email: '', password: '' });
  const [projectForm, setProjectForm] = useState({ name: '', description: '' });
  const [taskForm, setTaskForm] = useState({ title: '', description: '', priority: 'MEDIUM', assigneeId: '' });
  const [memberEmail, setMemberEmail] = useState('');
  const [expandedTaskId, setExpandedTaskId] = useState(null);
  const [comments, setComments] = useState({});
  const [commentText, setCommentText] = useState('');

  const selectedIdRef = useRef(null);
  selectedIdRef.current = selected?.id ?? null;
  const toastTimer = useRef(null);

  const showToast = useCallback((message) => {
    setToast(message);
    clearTimeout(toastTimer.current);
    toastTimer.current = setTimeout(() => setToast(''), 4000);
  }, []);

  const loadProjects = useCallback(async () => {
    const data = await api('/api/projects');
    setProjects(data);
    return data;
  }, []);

  const loadTasks = useCallback(async (projectId) => {
    setTasks(await api(`/api/projects/${projectId}/tasks`));
  }, []);

  const openProject = useCallback(async (project) => {
    setSelected(project);
    setExpandedTaskId(null);
    await loadTasks(project.id);
  }, [loadTasks]);

  // Validate a saved token on page load.
  useEffect(() => {
    if (!user) return;
    api('/api/auth/me')
      .then(async (me) => {
        setUser(me);
        await loadProjects();
        setUsers(await api('/api/users'));
      })
      .catch(() => logout());
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // Live updates: subscribe to the STOMP topic. The backend also publishes
  // to /topic/projects/{id}; /topic/projects receives every event, which is
  // all this single-page UI needs. On an event we refetch and show a toast,
  // so a second open tab updates without a manual refresh.
  useEffect(() => {
    if (!user) return;
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    const client = new Client({
      brokerURL: `${protocol}//${window.location.host}/ws`,
      reconnectDelay: 3000,
      onConnect: () => {
        client.subscribe('/topic/projects', async (frame) => {
          const event = JSON.parse(frame.body);
          showToast(`Live update: ${event.message}`);
          try {
            const fresh = await loadProjects();
            const openId = selectedIdRef.current;
            if (openId && event.projectId === openId) {
              if (event.type === 'PROJECT_DELETED') {
                setSelected(null);
                setTasks([]);
              } else {
                const updated = fresh.find((p) => p.id === openId);
                if (updated) setSelected(updated);
                await loadTasks(openId);
              }
            }
          } catch { /* a later manual action will surface any real error */ }
        });
      },
    });
    client.activate();
    return () => client.deactivate();
  }, [user, loadProjects, loadTasks, showToast]);

  async function run(action) {
    setError('');
    try {
      await action();
    } catch (e) {
      setError(e.message);
    }
  }

  function logout() {
    localStorage.removeItem('token');
    localStorage.removeItem('user');
    setUser(null);
    setProjects([]);
    setSelected(null);
    setTasks([]);
  }

  async function handleAuth(e) {
    e.preventDefault();
    await run(async () => {
      const path = authMode === 'login' ? '/api/auth/login' : '/api/auth/register';
      const data = await api(path, { method: 'POST', body: JSON.stringify(authForm) });
      localStorage.setItem('token', data.token);
      localStorage.setItem('user', JSON.stringify(data.user));
      setUser(data.user);
      await loadProjects();
      setUsers(await api('/api/users'));
    });
  }

  async function createProject(e) {
    e.preventDefault();
    await run(async () => {
      const project = await api('/api/projects', { method: 'POST', body: JSON.stringify(projectForm) });
      setProjectForm({ name: '', description: '' });
      await loadProjects();
      await openProject(project);
    });
  }

  async function deleteProject() {
    if (!window.confirm(`Delete project "${selected.name}" and all its tasks?`)) return;
    await run(async () => {
      await api(`/api/projects/${selected.id}`, { method: 'DELETE' });
      setSelected(null);
      setTasks([]);
      await loadProjects();
    });
  }

  async function addMember(e) {
    e.preventDefault();
    await run(async () => {
      const updated = await api(`/api/projects/${selected.id}/members`, {
        method: 'POST', body: JSON.stringify({ email: memberEmail }),
      });
      setMemberEmail('');
      setSelected(updated);
      await loadProjects();
    });
  }

  async function removeMember(userId) {
    await run(async () => {
      const updated = await api(`/api/projects/${selected.id}/members/${userId}`, { method: 'DELETE' });
      setSelected(updated);
      await loadProjects();
    });
  }

  async function createTask(e) {
    e.preventDefault();
    await run(async () => {
      await api(`/api/projects/${selected.id}/tasks`, {
        method: 'POST',
        body: JSON.stringify({
          ...taskForm,
          assigneeId: taskForm.assigneeId ? Number(taskForm.assigneeId) : null,
        }),
      });
      setTaskForm({ title: '', description: '', priority: 'MEDIUM', assigneeId: '' });
      await loadTasks(selected.id);
    });
  }

  async function changeStatus(task, status) {
    await run(async () => {
      await api(`/api/tasks/${task.id}/status`, { method: 'PATCH', body: JSON.stringify({ status }) });
      await loadTasks(selected.id);
    });
  }

  async function deleteTask(task) {
    if (!window.confirm(`Delete task "${task.title}"?`)) return;
    await run(async () => {
      await api(`/api/tasks/${task.id}`, { method: 'DELETE' });
      await loadTasks(selected.id);
    });
  }

  async function toggleComments(task) {
    if (expandedTaskId === task.id) {
      setExpandedTaskId(null);
      return;
    }
    setExpandedTaskId(task.id);
    await run(async () => {
      const data = await api(`/api/tasks/${task.id}/comments`);
      setComments((prev) => ({ ...prev, [task.id]: data }));
    });
  }

  async function addComment(e, task) {
    e.preventDefault();
    await run(async () => {
      await api(`/api/tasks/${task.id}/comments`, {
        method: 'POST', body: JSON.stringify({ text: commentText }),
      });
      setCommentText('');
      const data = await api(`/api/tasks/${task.id}/comments`);
      setComments((prev) => ({ ...prev, [task.id]: data }));
    });
  }

  const isAdmin = user?.role === 'ADMIN';

  if (!user) {
    return (
      <div className="auth-page">
        <div className="auth-card">
          <h1>Collaborative Task Manager</h1>
          <p className="muted">Projects, tasks, comments and live updates for your team.</p>
          {error && <div className="error">{error}</div>}
          <form onSubmit={handleAuth}>
            {authMode === 'register' && (
              <input placeholder="Your name" value={authForm.name} required
                onChange={(e) => setAuthForm({ ...authForm, name: e.target.value })} />
            )}
            <input placeholder="Email" type="email" value={authForm.email} required
              onChange={(e) => setAuthForm({ ...authForm, email: e.target.value })} />
            <input placeholder="Password" type="password" value={authForm.password} required
              onChange={(e) => setAuthForm({ ...authForm, password: e.target.value })} />
            <button className="primary" type="submit">
              {authMode === 'login' ? 'Log in' : 'Create account'}
            </button>
          </form>
          <button className="link" onClick={() => setAuthMode(authMode === 'login' ? 'register' : 'login')}>
            {authMode === 'login' ? 'New here? Create an account' : 'Already registered? Log in'}
          </button>
          <div className="demo-box">
            <strong>Demo accounts</strong>
            <button onClick={() => setAuthForm({ name: '', email: 'admin@demo.com', password: 'Admin@123' })}>
              Fill admin login (admin@demo.com / Admin@123)
            </button>
            <button onClick={() => setAuthForm({ name: '', email: 'member@demo.com', password: 'Member@123' })}>
              Fill member login (member@demo.com / Member@123)
            </button>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="layout">
      <header>
        <div>
          <h1>Collaborative Task Manager</h1>
          <span className="muted">Open this page in two tabs to see live WebSocket updates.</span>
        </div>
        <div className="header-user">
          <span>{user.name} <span className={`badge role-${user.role}`}>{user.role}</span></span>
          <button onClick={logout}>Log out</button>
        </div>
      </header>

      {error && <div className="error">{error}</div>}
      {toast && <div className="toast">{toast}</div>}

      <div className="content">
        <aside>
          <h2>Projects</h2>
          {projects.map((project) => (
            <button key={project.id}
              className={`project-item ${selected?.id === project.id ? 'active' : ''}`}
              onClick={() => run(() => openProject(project))}>
              <strong>{project.name}</strong>
              <span>{project.description || 'No description'}</span>
              <span className="muted">{project.members.length} member(s)</span>
            </button>
          ))}
          {projects.length === 0 && <p className="muted">No projects yet. Create your first one.</p>}

          <form className="card" onSubmit={createProject}>
            <h3>New project</h3>
            <input placeholder="Project name" value={projectForm.name} required
              onChange={(e) => setProjectForm({ ...projectForm, name: e.target.value })} />
            <textarea placeholder="Description" value={projectForm.description}
              onChange={(e) => setProjectForm({ ...projectForm, description: e.target.value })} />
            <button className="primary" type="submit">Create project</button>
          </form>
        </aside>

        <main>
          {!selected && <p className="muted big">Select a project to see its task board.</p>}

          {selected && (
            <>
              <div className="project-head">
                <div>
                  <h2>{selected.name}</h2>
                  <p className="muted">{selected.description}</p>
                  <p className="muted">Owner: {selected.owner.name}</p>
                </div>
                {isAdmin && <button className="danger" onClick={deleteProject}>Delete project</button>}
              </div>

              <section className="card">
                <h3>Members</h3>
                <div className="members">
                  {selected.members.map((member) => (
                    <span key={member.id} className="member-chip">
                      {member.name} ({member.role})
                      {isAdmin && member.id !== selected.owner.id && (
                        <button title="Remove member" onClick={() => removeMember(member.id)}>×</button>
                      )}
                    </span>
                  ))}
                </div>
                {isAdmin ? (
                  <form className="inline-form" onSubmit={addMember}>
                    <input placeholder="Add member by registered email" type="email"
                      value={memberEmail} required onChange={(e) => setMemberEmail(e.target.value)} />
                    <button type="submit">Add member</button>
                  </form>
                ) : (
                  <p className="muted">Only an ADMIN can add or remove members.</p>
                )}
              </section>

              <form className="card" onSubmit={createTask}>
                <h3>New task</h3>
                <input placeholder="Task title" value={taskForm.title} required
                  onChange={(e) => setTaskForm({ ...taskForm, title: e.target.value })} />
                <textarea placeholder="Description" value={taskForm.description}
                  onChange={(e) => setTaskForm({ ...taskForm, description: e.target.value })} />
                <div className="row">
                  <select value={taskForm.priority}
                    onChange={(e) => setTaskForm({ ...taskForm, priority: e.target.value })}>
                    <option value="LOW">Low priority</option>
                    <option value="MEDIUM">Medium priority</option>
                    <option value="HIGH">High priority</option>
                  </select>
                  <select value={taskForm.assigneeId}
                    onChange={(e) => setTaskForm({ ...taskForm, assigneeId: e.target.value })}>
                    <option value="">Unassigned</option>
                    {users.map((u) => <option key={u.id} value={u.id}>{u.name}</option>)}
                  </select>
                  <button className="primary" type="submit">Create task</button>
                </div>
              </form>

              <div className="board">
                {STATUSES.map(({ key, label }) => (
                  <section key={key} className="column">
                    <h3>{label} ({tasks.filter((t) => t.status === key).length})</h3>
                    {tasks.filter((t) => t.status === key).map((task) => (
                      <article key={task.id} className="task-card">
                        <div className="row between">
                          <strong>{task.title}</strong>
                          <span className={`badge priority-${task.priority}`}>{task.priority}</span>
                        </div>
                        {task.description && <p>{task.description}</p>}
                        <p className="muted">
                          {task.assignee ? `Assigned to ${task.assignee.name}` : 'Unassigned'}
                          {' · '}by {task.createdBy.name}
                        </p>
                        <div className="row">
                          <select value={task.status} onChange={(e) => changeStatus(task, e.target.value)}>
                            {STATUSES.map((s) => <option key={s.key} value={s.key}>{s.label}</option>)}
                          </select>
                          <button onClick={() => toggleComments(task)}>
                            {expandedTaskId === task.id ? 'Hide comments' : 'Comments'}
                          </button>
                          {isAdmin && <button className="danger" onClick={() => deleteTask(task)}>Delete</button>}
                        </div>

                        {expandedTaskId === task.id && (
                          <div className="comments">
                            {(comments[task.id] || []).map((comment) => (
                              <p key={comment.id}>
                                <strong>{comment.author.name}:</strong> {comment.text}
                              </p>
                            ))}
                            {(comments[task.id] || []).length === 0 && <p className="muted">No comments yet.</p>}
                            <form className="inline-form" onSubmit={(e) => addComment(e, task)}>
                              <input placeholder="Write a comment" value={commentText} required
                                onChange={(e) => setCommentText(e.target.value)} />
                              <button type="submit">Post</button>
                            </form>
                          </div>
                        )}
                      </article>
                    ))}
                  </section>
                ))}
              </div>
            </>
          )}
        </main>
      </div>
    </div>
  );
}

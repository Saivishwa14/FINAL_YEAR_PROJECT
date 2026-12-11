import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { apiFetch } from '../api/client';
import CompanyLogo from './CompanyLogo';

export default function SelectCompany({ user, onUpdateCompany }) {
  const [companies, setCompanies] = useState([]);
  const [company, setCompany] = useState(user.targetCompany || '');
  const [role, setRole] = useState(user.targetRole || '');
  const [pending, setPending] = useState(false);
  const [error, setError] = useState('');
  const navigate = useNavigate();

  useEffect(() => {
    apiFetch('/users/companies').then(setCompanies).catch(e => setError(e.message));
  }, []);

  const target = companies.find(item => item.name === company);
  const selectedRole = target?.roles.find(item => item.name === role);

  async function save(event) {
    event.preventDefault();
    setPending(true);
    setError('');
    try {
      const result = await apiFetch('/users/company', {
        method: 'PUT', body: JSON.stringify({ company, role }),
      });
      onUpdateCompany(result.targetCompany, result.targetRole);
      navigate('/', { replace: true });
    } catch (e) {
      setError(e.message);
    } finally {
      setPending(false);
    }
  }

  return <section className="glass-card setup-panel">
    <h1>Choose your interview target</h1>
    <p>Pick a company and role to tailor your interview questions and resume check.</p>
    <form className="setup-form" onSubmit={save}>
      <label>Company
        <select className="form-control" value={target?.name || ''} onChange={e => { setCompany(e.target.value); setRole(''); }} required>
          <option value="">Select a company</option>
          {companies.map(item => <option key={item.name} value={item.name}>{item.name === 'General' ? 'General practice' : item.name}</option>)}
        </select>
      </label>
      <label>Role
        <select className="form-control" value={selectedRole?.name || ''} onChange={e => setRole(e.target.value)} required disabled={!target}>
          <option value="">Select a role</option>
          {target?.roles.map(item => <option key={item.name}>{item.name}</option>)}
        </select>
      </label>
      {target && <div className="company-preview"><CompanyLogo company={target.name} /><strong>{target.name}</strong></div>}
      {selectedRole && <p><strong>Skills checked</strong> {selectedRole.skills.map(skill => skill.name).join(' · ')}</p>}
      <button className="btn-primary" disabled={!selectedRole || pending}>{pending ? 'Saving…' : 'Continue to dashboard'}</button>
      {error && <p role="alert">{error}</p>}
    </form>
  </section>;
}

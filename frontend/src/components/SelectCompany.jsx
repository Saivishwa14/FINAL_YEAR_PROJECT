import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ArrowRight, Check, Briefcase, Award } from 'lucide-react';

const API_BASE = 'http://localhost:8080/api';

const COMPANIES = [
  {
    id: 'TCS',
    name: 'TCS',
    desc: 'Tata Consultancy Services - largest Indian multinational IT service provider.',
    gradient: 'linear-gradient(135deg, #1F57B3 0%, #0088CC 100%)',
    textColor: '#ffffff',
    roles: [
      {
        id: 'TCS Ninja',
        name: 'TCS Ninja Developer',
        desc: 'Entry-level development role evaluating fundamental coding (C/C++/Java/Python), SQL, operating systems, and basic analytical skills.',
        skills: ['C/Java/Python', 'SQL basics', 'Aptitude', 'Data Structures']
      },
      {
        id: 'TCS Digital',
        name: 'TCS Digital Developer',
        desc: 'Premium role evaluating advanced coding skills, Cloud concepts, AI/ML basics, Full Stack architecture, and system integration.',
        skills: ['Advanced DSA', 'Cloud Computing', 'Full-Stack development', 'AI/ML concepts']
      },
      {
        id: 'Systems Engineer',
        name: 'Systems Engineer',
        desc: 'Evaluates operating systems, infrastructure administration, Linux shell scripting, networking, and system security fundamentals.',
        skills: ['Operating Systems', 'Networking', 'Shell Scripting', 'IT Infrastructure']
      }
    ]
  },
  {
    id: 'Infosys',
    name: 'Infosys',
    desc: 'Infosys - global leader in next-generation digital services and consulting.',
    gradient: 'linear-gradient(135deg, #007CC3 0%, #005082 100%)',
    textColor: '#ffffff',
    roles: [
      {
        id: 'Systems Engineer',
        name: 'Systems Engineer',
        desc: 'Evaluates basic algorithms, relational database fundamentals, object-oriented programming concepts (Java/Python/C#), and software engineering principles.',
        skills: ['OOPs Concepts', 'SQL', 'Basic Coding', 'Web fundamentals']
      },
      {
        id: 'Digital Specialist Engineer',
        name: 'Digital Specialist Engineer (DSE)',
        desc: 'Focuses on application programming, modern framework technologies (React/Node), web services APIs, and relational/NoSQL databases.',
        skills: ['React/Node.js', 'REST APIs', 'Database Design', 'DSA']
      },
      {
        id: 'Specialist Programmer',
        name: 'Specialist Programmer (SP)',
        desc: 'Elite developer track evaluating advanced competitive programming, complex system designs, microservices, scaling issues, and low-level optimization.',
        skills: ['Competitive Programming', 'System Design', 'Algorithms', 'High Performance Systems']
      }
    ]
  },
  {
    id: 'Wipro',
    name: 'Wipro',
    desc: 'Wipro - leading global IT, consulting and business process services company.',
    gradient: 'linear-gradient(135deg, #6366f1 0%, #3b82f6 100%)',
    textColor: '#ffffff',
    roles: [
      {
        id: 'Project Engineer',
        name: 'Project Engineer',
        desc: 'Entry-level engineering role evaluating core language concepts, manual and automation testing fundamentals, SQL query formulation, and SDLC phases.',
        skills: ['Java/C++', 'Testing concepts', 'SQL Queries', 'SDLC']
      },
      {
        id: 'Wipro Star',
        name: 'Wipro Star Developer',
        desc: 'Evaluates complex analytical reasoning, advanced programming logic, multi-threading, database indexing, and enterprise system design.',
        skills: ['Advanced Coding', 'Database Optimization', 'OOPs Design', 'Concurrency']
      }
    ]
  },
  {
    id: 'Cognizant',
    name: 'Cognizant',
    desc: 'Cognizant - leading technology services provider helping clients modernize technology.',
    gradient: 'linear-gradient(135deg, #111827 0%, #374151 100%)',
    textColor: '#ffffff',
    roles: [
      {
        id: 'Programmer Analyst',
        name: 'Programmer Analyst',
        desc: 'Evaluates debugging expertise, language fundamentals (Java/C#), testing methodologies, SQL databases, and ticket resolution logic.',
        skills: ['Debugging', 'SQL Basics', 'Core Java/.NET', 'Software Testing']
      },
      {
        id: 'GenC Elevate',
        name: 'GenC Elevate Developer',
        desc: 'Focuses on backend services, modern web frontend tech, intermediate data structures, and database mapping framework implementations (e.g. Hibernate).',
        skills: ['Web Frameworks', 'Data Structures', 'Database integrations', 'JavaScript']
      }
    ]
  },
  {
    id: 'Reliance Jio',
    name: 'Reliance Jio',
    desc: 'Jio - digital services company providing LTE networks and tech ecosystems in India.',
    gradient: 'linear-gradient(135deg, #0f3cc9 0%, #1d4ed8 100%)',
    textColor: '#ffffff',
    roles: [
      {
        id: 'Software Development Engineer',
        name: 'Software Development Engineer',
        desc: 'Evaluates building high-scale backends, API optimization, MVC architectures, caching strategies, and telemetry instrumentation.',
        skills: ['API Development', 'Java/Go/Python', 'SQL & NoSQL', 'System Design']
      },
      {
        id: 'Cloud & DevOps Engineer',
        name: 'Cloud & DevOps Engineer',
        desc: 'Evaluates understanding of Docker/Kubernetes container orchestration, cloud configurations (AWS/Azure/GCP), CI/CD scripting, and site reliability.',
        skills: ['Docker/K8s', 'CI/CD Pipelines', 'AWS/GCP', 'Linux Internals']
      }
    ]
  },
  {
    id: 'Flipkart',
    name: 'Flipkart',
    desc: 'Flipkart - India\'s leading e-commerce marketplace powered by cutting-edge tech.',
    gradient: 'linear-gradient(135deg, #183fa1 0%, #2874f0 100%)',
    textColor: '#ffffff',
    roles: [
      {
        id: 'SDE-1',
        name: 'Software Development Engineer I (SDE-1)',
        desc: 'Highly rigorous tech interview evaluating clean object-oriented design patterns, complex algorithms, caching, rate-limiters, and transaction logic.',
        skills: ['Algorithms', 'Object Oriented Design', 'Concurrency', 'System Design']
      },
      {
        id: 'UI Engineer I',
        name: 'UI Engineer I',
        desc: 'Evaluates deep frontend expertise, browser rendering performance, asynchronous programming, custom state managers, and CSS/HTML layouts.',
        skills: ['React/JavaScript', 'Web Performance', 'DOM architecture', 'CSS Layouts']
      },
      {
        id: 'Data Analyst',
        name: 'Data Analyst',
        desc: 'Evaluates descriptive analytics, SQL window functions, query tuning, basic python pandas manipulation, and statistical distribution modeling.',
        skills: ['SQL/Window Functions', 'Pandas/Python', 'Statistics', 'Data Visualization']
      }
    ]
  },
  {
    id: 'Zomato',
    name: 'Zomato',
    desc: 'Zomato - food delivery and restaurant search platform catering to millions daily.',
    gradient: 'linear-gradient(135deg, #cb202d 0%, #ef4444 100%)',
    textColor: '#ffffff',
    roles: [
      {
        id: 'Software Engineer',
        name: 'Software Engineer',
        desc: 'Evaluates real-time geo-spatial processing, concurrency, queueing systems (Kafka), pub-sub patterns, and ultra-low latency API design.',
        skills: ['High Throughput Systems', 'Kafka/Redis', 'Node.js/Go/Python', 'DSA']
      },
      {
        id: 'Mobile Developer (iOS/Android)',
        name: 'Mobile Developer (iOS/Android)',
        desc: 'Evaluates mobile application lifecycles, memory profiles, offline synchronization, location APIs, and smooth UI frame rendering.',
        skills: ['Swift/Kotlin', 'Mobile Architecture', 'Offline Sync', 'Location APIs']
      }
    ]
  },
  {
    id: 'Swiggy',
    name: 'Swiggy',
    desc: 'Swiggy - premier on-demand delivery platform with robust logistics tech.',
    gradient: 'linear-gradient(135deg, #fc8019 0%, #ff9e47 100%)',
    textColor: '#ffffff',
    roles: [
      {
        id: 'SDE-1',
        name: 'Software Development Engineer I (SDE-1)',
        desc: 'Focuses on microservice partitioning, clean interface design, algorithms, database transaction handling, and resilience patterns.',
        skills: ['Data Structures', 'Microservices', 'REST APIs', 'Java/Go']
      },
      {
        id: 'QA Automation Engineer',
        name: 'QA Automation Engineer',
        desc: 'Evaluates API automation testing, test execution speed, writing stable UI tests, and continuous test pipelines.',
        skills: ['Selenium/Playwright', 'API Automation', 'Test Strategy', 'CICD testing']
      }
    ]
  },
  {
    id: 'Paytm',
    name: 'Paytm',
    desc: 'Paytm - India\'s pioneer financial services app & payment systems provider.',
    gradient: 'linear-gradient(135deg, #00b9f5 0%, #002e6e 100%)',
    textColor: '#ffffff',
    roles: [
      {
        id: 'Backend Engineer',
        name: 'Backend Engineer',
        desc: 'Evaluates high-security financial transactions, double-entry accounting schemas, strict API security, encryption standards, and thread safety.',
        skills: ['Java/Spring Boot', 'Transaction Security', 'Concurrency', 'SQL Integrity']
      },
      {
        id: 'DevOps Engineer',
        name: 'DevOps Engineer',
        desc: 'Evaluates automated configuration management, security hardening, virtual private clouds, network firewalls, and kubernetes operations.',
        skills: ['Kubernetes', 'Cloud Security', 'Terraform', 'Monitoring']
      }
    ]
  },
  {
    id: 'Zoho',
    name: 'Zoho',
    desc: 'Zoho - Indian technology company producing Web-based business tools.',
    gradient: 'linear-gradient(135deg, #009e49 0%, #e20613 100%)',
    textColor: '#ffffff',
    roles: [
      {
        id: 'Software Developer',
        name: 'Software Developer',
        desc: 'Evaluates strong custom programming logic without external libraries, system memory footprint optimization, custom web architectures, and algorithms.',
        skills: ['C/Java', 'Custom Frameworks', 'Algorithms', 'Logic & Aptitude']
      },
      {
        id: 'Frontend Web Developer',
        name: 'Frontend Web Developer',
        desc: 'Evaluates pure Vanilla Javascript mastery, DOM manipulation optimization, rendering loop speeds, custom components, and layouts.',
        skills: ['Vanilla JS', 'DOM manipulation', 'HTML5/CSS3', 'Web UI optimization']
      }
    ]
  },
  {
    id: 'Freshworks',
    name: 'Freshworks',
    desc: 'Freshworks - multi-national SaaS company providing business software products.',
    gradient: 'linear-gradient(135deg, #0052cc 0%, #00a3ff 100%)',
    textColor: '#ffffff',
    roles: [
      {
        id: 'Software Engineer',
        name: 'Software Engineer',
        desc: 'Evaluates multi-tenant SaaS application design, REST API specifications, webhook configurations, and database relations.',
        skills: ['Ruby on Rails/Java/Node', 'SaaS Architecture', 'REST APIs', 'Relational DBs']
      },
      {
        id: 'Product Analyst',
        name: 'Product Analyst',
        desc: 'Evaluates usage cohort analysis, SQL aggregation queries, KPI dashboards, product funnel analytics, and customer success indicators.',
        skills: ['SQL/Cohorts', 'Product Metrics', 'Excel & BI Tools', 'A/B Testing']
      }
    ]
  },
  {
    id: 'General',
    name: 'General Mock',
    desc: 'General Mock - tailored for standard college and campus placements.',
    gradient: 'linear-gradient(135deg, #8b5cf6 0%, #06b6d4 100%)',
    textColor: '#ffffff',
    roles: [
      {
        id: 'General SDE',
        name: 'General Software Engineer',
        desc: 'Standard tech interview assessing database concepts, computer networks, object-oriented concepts, and basic data structures.',
        skills: ['DBMS', 'Computer Networks', 'OOPs', 'Basic DSA']
      },
      {
        id: 'General QA',
        name: 'General Quality Analyst',
        desc: 'Standard QA interview evaluating test case generation, test strategies, exploratory testing, and basic automation.',
        skills: ['Test Case Writing', 'Manual Testing', 'QA Methodologies', 'Agile']
      },
      {
        id: 'General PM',
        name: 'General Product Manager',
        desc: 'Standard PM mock session focused on product design, estimation, user research, and generic metrics.',
        skills: ['Product Sense', 'Guesstimates', 'Behavioral metrics', 'Design thinking']
      }
    ]
  }
];

export default function SelectCompany({ user, onUpdateCompany }) {
  const [selectedCompany, setSelectedCompany] = useState(user?.targetCompany || '');
  const [selectedRole, setSelectedRole] = useState(user?.targetRole || '');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const navigate = useNavigate();

  const handleCompanySelect = (companyId) => {
    setSelectedCompany(companyId);
    const company = COMPANIES.find(c => c.id === companyId);
    if (company && company.roles && company.roles.length > 0) {
      if (user?.targetCompany === companyId && company.roles.some(r => r.id === user?.targetRole)) {
        setSelectedRole(user.targetRole);
      } else {
        setSelectedRole(company.roles[0].id);
      }
    } else {
      setSelectedRole('');
    }
  };

  const handleRoleSelect = (roleId) => {
    setSelectedRole(roleId);
  };

  const handleConfirm = async () => {
    if (!selectedCompany) {
      setError('Please select a company to proceed');
      return;
    }
    if (!selectedRole) {
      setError('Please select a role to proceed');
      return;
    }

    setLoading(true);
    setError('');

    try {
      const token = localStorage.getItem('interview_iq_token');
      const response = await fetch(`${API_BASE}/users/company`, {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token}`
        },
        body: JSON.stringify({ 
          company: selectedCompany,
          role: selectedRole
        })
      });

      if (!response.ok) {
        const data = await response.json();
        throw new Error(data.error || 'Failed to update target details');
      }

      const resData = await response.json();
      onUpdateCompany(resData.targetCompany, resData.targetRole);
      navigate('/');
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  const currentCompanyObj = COMPANIES.find(c => c.id === selectedCompany);
  const currentRoleObj = currentCompanyObj?.roles?.find(r => r.id === selectedRole);

  return (
    <div style={{
      minHeight: '85vh',
      display: 'flex',
      flexDirection: 'column',
      justifyContent: 'center',
      alignItems: 'center',
      padding: '40px 0'
    }} className="animate-fade-in">
      <div className="glass-card" style={{ width: '100%', maxWidth: '900px', padding: '32px' }}>
        <div style={{ textAlign: 'center', marginBottom: '36px' }}>
          <h2 style={{ fontSize: '2.4rem', fontWeight: 800, marginBottom: '12px', background: 'linear-gradient(135deg, #fff 0%, #a5b4fc 100%)', WebkitBackgroundClip: 'text', WebkitTextFillColor: 'transparent' }}>
            Select Your Target Company & Role
          </h2>
          <p style={{ color: 'var(--text-secondary)', fontSize: '1rem', maxWidth: '650px', margin: '0 auto', lineHeight: 1.6 }}>
            Select your preferred recruiter or placement mock path. We'll fine-tune the AI questions, topic emphasis, and grading rigor to match real-world expectations.
          </p>
        </div>

        {error && (
          <div style={{
            background: 'rgba(239, 68, 68, 0.1)',
            border: '1px solid rgba(239, 68, 68, 0.3)',
            borderRadius: '8px',
            padding: '12px',
            color: 'var(--danger)',
            fontSize: '0.85rem',
            marginBottom: '24px',
            textAlign: 'center'
          }}>
            {error}
          </div>
        )}

        <h3 style={{ fontSize: '1.2rem', fontWeight: 700, marginBottom: '16px', color: 'var(--text-primary)', display: 'flex', alignItems: 'center', gap: '8px' }}>
          <span style={{ display: 'inline-flex', alignItems: 'center', justifyContent: 'center', width: '24px', height: '24px', borderRadius: '50%', background: 'var(--primary-glow)', color: 'var(--primary)', fontSize: '0.85rem', fontWeight: 800 }}>1</span>
          Select Recruiter/Company in India
        </h3>

        {/* Companies Grid */}
        <div style={{
          display: 'grid',
          gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))',
          gap: '16px',
          marginBottom: '36px'
        }}>
          {COMPANIES.map((company) => {
            const isSelected = selectedCompany === company.id;
            return (
              <div
                key={company.id}
                onClick={() => handleCompanySelect(company.id)}
                className="glass-card interactive"
                style={{
                  padding: '18px',
                  cursor: 'pointer',
                  border: isSelected ? '2px solid var(--secondary)' : '1px solid var(--border-glass)',
                  boxShadow: isSelected ? '0 0 20px rgba(6, 182, 212, 0.2)' : 'none',
                  display: 'flex',
                  flexDirection: 'column',
                  gap: '10px',
                  position: 'relative',
                  background: isSelected ? 'rgba(20, 32, 60, 0.5)' : 'var(--bg-card)',
                  transition: 'all 0.3s cubic-bezier(0.4, 0, 0.2, 1)'
                }}
              >
                <div style={{
                  width: '40px',
                  height: '40px',
                  borderRadius: '8px',
                  background: company.gradient,
                  display: 'flex',
                  justifyContent: 'center',
                  alignItems: 'center',
                  fontWeight: 800,
                  fontSize: '1rem',
                  color: company.textColor
                }}>
                  {company.name.substring(0, 2)}
                </div>

                <div>
                  <h4 style={{ margin: '0 0 2px 0', fontSize: '1.05rem', fontWeight: 700 }}>{company.name}</h4>
                  <p style={{ color: 'var(--text-secondary)', fontSize: '0.75rem', margin: 0, lineHeight: 1.35 }}>
                    {company.desc}
                  </p>
                </div>

                {isSelected && (
                  <div style={{
                    position: 'absolute',
                    top: '10px',
                    right: '10px',
                    width: '18px',
                    height: '18px',
                    borderRadius: '50%',
                    background: 'var(--secondary)',
                    display: 'flex',
                    justifyContent: 'center',
                    alignItems: 'center',
                    color: '#ffffff'
                  }}>
                    <Check size={10} />
                  </div>
                )}
              </div>
            );
          })}
        </div>

        {/* Roles Selection */}
        {selectedCompany && currentCompanyObj && (
          <div className="animate-fade-in" style={{ marginBottom: '36px' }}>
            <h3 style={{ fontSize: '1.2rem', fontWeight: 700, marginBottom: '16px', color: 'var(--text-primary)', display: 'flex', alignItems: 'center', gap: '8px' }}>
              <span style={{ display: 'inline-flex', alignItems: 'center', justifyContent: 'center', width: '24px', height: '24px', borderRadius: '50%', background: 'var(--primary-glow)', color: 'var(--primary)', fontSize: '0.85rem', fontWeight: 800 }}>2</span>
              Choose Target Role at {currentCompanyObj.name}
            </h3>

            <div style={{
              display: 'flex',
              flexWrap: 'wrap',
              gap: '12px',
              marginBottom: '20px'
            }}>
              {currentCompanyObj.roles.map((role) => {
                const isRoleSelected = selectedRole === role.id;
                return (
                  <button
                    key={role.id}
                    onClick={() => handleRoleSelect(role.id)}
                    type="button"
                    style={{
                      padding: '10px 20px',
                      borderRadius: '30px',
                      border: isRoleSelected ? '1px solid var(--secondary)' : '1px solid var(--border-glass)',
                      background: isRoleSelected ? 'var(--secondary-glow)' : 'rgba(255,255,255,0.03)',
                      color: isRoleSelected ? 'var(--secondary)' : 'var(--text-secondary)',
                      cursor: 'pointer',
                      fontWeight: 600,
                      fontSize: '0.9rem',
                      display: 'flex',
                      alignItems: 'center',
                      gap: '8px',
                      boxShadow: isRoleSelected ? '0 0 15px rgba(6, 182, 212, 0.15)' : 'none',
                      transition: 'all 0.2s ease'
                    }}
                  >
                    <Briefcase size={14} />
                    {role.name}
                    {isRoleSelected && <Check size={14} />}
                  </button>
                );
              })}
            </div>

            {/* Role Details Panel */}
            {selectedRole && currentRoleObj && (
              <div style={{
                background: 'rgba(13, 20, 38, 0.6)',
                border: '1px solid var(--border-glass)',
                borderRadius: '12px',
                padding: '20px',
                display: 'flex',
                flexDirection: 'column',
                gap: '16px',
                transition: 'all 0.3s ease'
              }} className="animate-fade-in">
                <div>
                  <h4 style={{ margin: '0 0 8px 0', color: 'var(--text-primary)', display: 'flex', alignItems: 'center', gap: '8px', fontSize: '1.1rem' }}>
                    <Award size={18} style={{ color: 'var(--secondary)' }} />
                    Role Description: {currentRoleObj.name}
                  </h4>
                  <p style={{ color: 'var(--text-secondary)', fontSize: '0.88rem', lineHeight: 1.5, margin: 0 }}>
                    {currentRoleObj.desc}
                  </p>
                </div>

                <div>
                  <h5 style={{ margin: '0 0 8px 0', color: 'var(--text-muted)', fontSize: '0.8rem', textTransform: 'uppercase', letterSpacing: '0.05em' }}>
                    Core Evaluated Skills
                  </h5>
                  <div style={{ display: 'flex', flexWrap: 'wrap', gap: '8px' }}>
                    {currentRoleObj.skills.map((skill, index) => (
                      <span
                        key={index}
                        style={{
                          background: 'rgba(139, 92, 246, 0.1)',
                          border: '1px solid rgba(139, 92, 246, 0.2)',
                          color: '#c084fc',
                          padding: '4px 10px',
                          borderRadius: '6px',
                          fontSize: '0.75rem',
                          fontWeight: 600
                        }}
                      >
                        {skill}
                      </span>
                    ))}
                  </div>
                </div>
              </div>
            )}
          </div>
        )}

        {/* Navigation Actions */}
        <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '16px', borderTop: '1px solid var(--border-glass)', paddingTop: '24px' }}>
          <button
            onClick={() => navigate('/')}
            className="btn-secondary"
            disabled={loading}
          >
            Cancel
          </button>
          <button
            onClick={handleConfirm}
            className="btn-primary"
            disabled={loading || !selectedCompany || !selectedRole}
            style={{ minWidth: '180px', justifyContent: 'center' }}
          >
            {loading ? 'Saving Preference...' : (
              <>
                Confirm Selections <ArrowRight size={16} />
              </>
            )}
          </button>
        </div>
      </div>
    </div>
  );
}

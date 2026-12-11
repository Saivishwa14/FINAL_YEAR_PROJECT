import { useState } from 'react';

const domains = {
  TCS: 'tcs.com', Infosys: 'infosys.com', Wipro: 'wipro.com', Cognizant: 'cognizant.com',
  'Reliance Jio': 'jio.com', Flipkart: 'flipkart.com', Zomato: 'zomato.com', Swiggy: 'swiggy.com',
  Paytm: 'paytm.com', Zoho: 'zoho.com', Freshworks: 'freshworks.com', Accenture: 'accenture.com',
  Capgemini: 'capgemini.com', HCLTech: 'hcltech.com', 'Tech Mahindra': 'techmahindra.com',
  Amazon: 'amazon.com', Microsoft: 'microsoft.com', Google: 'google.com', IBM: 'ibm.com',
  Deloitte: 'deloitte.com', Oracle: 'oracle.com', Salesforce: 'salesforce.com',
};

export default function CompanyLogo({ company }) {
  const [unavailable, setUnavailable] = useState(null);
  const domain = domains[company];
  const extension = company === 'HCLTech' ? 'jpg' : 'png';
  return <span className="company-logo" aria-hidden="true">
    {domain && unavailable !== company
      ? <img src={`${import.meta.env.BASE_URL}companies/${domain}.${extension}`}
          alt="" onError={() => setUnavailable(company)} />
      : company.slice(0, 2).toUpperCase()}
  </span>;
}

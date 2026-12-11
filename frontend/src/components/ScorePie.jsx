import { Chart as ChartJS, ArcElement, Tooltip } from 'chart.js';
import { Pie } from 'react-chartjs-2';

ChartJS.register(ArcElement, Tooltip);

const bands = [
  { label: 'Strong', range: '80–100', color: '#34d399', min: 8 },
  { label: 'Developing', range: '60–79', color: '#6299e7', min: 6 },
  { label: 'Needs practice', range: 'Below 60', color: '#fbbf24', min: 0 },
];

export default function ScorePie({ interviews }) {
  const counts = [0, 0, 0];
  for (const interview of interviews) {
    if (!Number.isFinite(interview.overallScore)) continue;
    const band = bands.findIndex(item => interview.overallScore >= item.min);
    if (band >= 0) counts[band]++;
  }
  if (!counts.some(Boolean)) return <p>Complete an interview to see your score distribution.</p>;
  return <div className="score-pie">
    <div className="score-pie-chart" aria-hidden="true">
      <Pie data={{ labels: bands.map(band => band.label), datasets: [{ data: counts,
        backgroundColor: bands.map(band => band.color), borderColor: '#192638', borderWidth: 2 }] }} />
    </div>
    <ul className="score-pie-legend" aria-label="Completed interviews by score range">
      {bands.map((band, index) => <li key={band.label}>
        <span className="score-pie-key" style={{ background: band.color }} />
        <span>{band.label} <small>({band.range})</small></span>
        <strong>{counts[index]}</strong>
      </li>)}
    </ul>
  </div>;
}

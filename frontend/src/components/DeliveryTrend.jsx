import { Chart as ChartJS, CategoryScale, LinearScale, PointElement, LineElement, Tooltip, Legend } from 'chart.js';
import { Line } from 'react-chartjs-2';

ChartJS.register(CategoryScale, LinearScale, PointElement, LineElement, Tooltip, Legend);

const series = [
  ['eyeContactPercent', 'Camera alignment %', '#22d3ee', 'percent'],
  ['volumeRms', 'Volume RMS', '#a78bfa', 'volume'],
  ['fluency', 'Filler-based fluency %', '#34d399', 'percent'],
  ['fillerRate', 'Fillers/min', '#fbbf24', 'pace'],
  ['wordsPerMinute', 'Words/min', '#f472b6', 'pace'],
];

export default function DeliveryTrend({ points, labels }) {
  const datasets = series.filter(([key]) => points.some(point => point?.[key] != null))
    .map(([key, label, borderColor, yAxisID]) => ({
      label, borderColor, yAxisID, data: points.map(point => point?.[key] ?? null),
    }));
  if (!datasets.length) return <p>No timed speech or camera measurements available.</p>;
  return <Line data={{ labels, datasets }} options={{ scales: {
    percent: { min: 0, max: 100, position: 'left', display: 'auto' },
    volume: { min: 0, max: 1, position: 'right', display: 'auto', grid: { drawOnChartArea: false } },
    pace: { min: 0, position: 'right', display: 'auto', grid: { drawOnChartArea: false } },
  } }} />;
}


interface MetricCardProps {
  title: string;
  value: string;
  unit: string;
  icon: string;
  description: string;
}

function MetricCard({
  title,
  value,
  unit,
  icon,
  description,
}: MetricCardProps) {
  return (
    <div className="metric-card">
      <div className="metric-card-top">
        <h3>{title}</h3>
        <span className="metric-icon">{icon}</span>
      </div>

      <div className="metric-value">
        <span>{value}</span>
        <small>{unit}</small>
      </div>

      <p className="metric-description">{description}</p>
    </div>
  );
}

export default MetricCard;

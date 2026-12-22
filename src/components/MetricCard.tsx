
interface MetricCardProps {
  title: string;
  value: string;
  unit: string;
  icon: string;
  description: string;
  status?: string;
  detail?: string;
}

function MetricCard({
  title,
  value,
  unit,
  icon,
  description,
  status,
  detail,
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

      {status && (
        <div className="metric-extra">
          <span>{status}</span>
          {detail && <span>{detail}</span>}
        </div>
      )}
    </div>
  );
}

export default MetricCard;

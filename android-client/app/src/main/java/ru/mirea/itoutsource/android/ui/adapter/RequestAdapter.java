package ru.mirea.itoutsource.android.ui.adapter;

import android.view.*;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.*;
import java.util.function.Consumer;
import ru.mirea.itoutsource.android.R;
import ru.mirea.itoutsource.android.model.ApiModels.RequestItem;
import ru.mirea.itoutsource.android.util.UiText;

public final class RequestAdapter extends RecyclerView.Adapter<RequestAdapter.Holder> {
  private final List<RequestItem> items = new ArrayList<>();
  private final Set<String> selected = new LinkedHashSet<>();
  private final Consumer<RequestItem> open;
  private final Runnable selectionChanged;

  public RequestAdapter(Consumer<RequestItem> o, Runnable s) {
    open = o;
    selectionChanged = s;
  }

  public void submit(List<RequestItem> rows) {
    items.clear();
    if (rows != null) items.addAll(rows);
    notifyDataSetChanged();
  }

  public List<String> selected() {
    return new ArrayList<>(selected);
  }

  public void clearSelection() {
    selected.clear();
    notifyDataSetChanged();
    selectionChanged.run();
  }

  public void selectPage() {
    for (RequestItem item : items) selected.add(item.publicId);
    notifyDataSetChanged();
    selectionChanged.run();
  }

  private void toggle(RequestItem i) {
    if (!selected.remove(i.publicId)) selected.add(i.publicId);
    notifyDataSetChanged();
    selectionChanged.run();
  }

  @NonNull
  @Override
  public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
    return new Holder(
        LayoutInflater.from(parent.getContext()).inflate(R.layout.item_simple, parent, false));
  }

  @Override
  public void onBindViewHolder(@NonNull Holder h, int p) {
    RequestItem i = items.get(p);
    boolean on = selected.contains(i.publicId);
    h.title.setText((on ? "✓ " : "") + "№" + i.requestNumber + " · " + i.title);
    h.subtitle.setText(
        UiText.status(i.status)
            + " · "
            + UiText.priority(i.priority)
            + "\n"
            + i.categoryName
            + (i.archived ? " · Архив" : "")
            + "\n"
            + UiText.date(i.createdAt)
            + " · "
            + String.join(", ", i.tags == null ? Collections.emptySet() : i.tags));
    h.itemView.setAlpha(on ? 0.65f : 1f);
    h.itemView.setOnClickListener(
        v -> {
          if (selected.isEmpty()) open.accept(i);
          else toggle(i);
        });
    h.itemView.setOnLongClickListener(
        v -> {
          toggle(i);
          return true;
        });
  }

  @Override
  public int getItemCount() {
    return items.size();
  }

  static class Holder extends RecyclerView.ViewHolder {
    final TextView title, subtitle;

    Holder(View v) {
      super(v);
      title = v.findViewById(R.id.title);
      subtitle = v.findViewById(R.id.subtitle);
    }
  }
}

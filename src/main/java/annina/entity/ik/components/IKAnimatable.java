package annina.entity.ik.components;

import annina.entity.ik.model.ModelAccessor;

import java.util.List;

public interface IKAnimatable<E extends IKAnimatable<E>> {
    List<IKModelComponent<E>> getComponents();

    double getSize();

    default boolean containsComponent(Class type) {
        return !this.getComponents().stream().filter(eikModelComponent -> eikModelComponent.getClass() == type).toList().isEmpty();
    }

    default List<? extends IKModelComponent<E>> getComponentOfType(Class type) {
        return this.getComponents().stream().filter(eikModelComponent -> eikModelComponent.getClass() == type).toList();
    }

    default void addComponent(IKModelComponent<E> component) {
        this.getComponents().add(component);
    }

    default void tickComponentsClient(E animatable, ModelAccessor model) {
        this.getComponents().forEach(ikModelComponent -> ikModelComponent.tickClient(animatable, model));
    }

    default void tickComponentsServer(E animatable) {
        this.getComponents().forEach(ikModelComponent -> ikModelComponent.tickServer(animatable));
    }

    default void getModelPositions(E animatable, ModelAccessor model) {
        this.getComponents().forEach(ikModelComponent -> ikModelComponent.getModelPositions(animatable, model));
    }

}
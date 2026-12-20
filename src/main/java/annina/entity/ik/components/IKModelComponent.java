package annina.entity.ik.components;


import annina.entity.ik.model.ModelAccessor;

public interface IKModelComponent<E extends IKAnimatable<E>> {
    void tickServer(E animatable);

    void tickClient(E animatable, ModelAccessor model);

    void getModelPositions(E animatable, ModelAccessor model);

}
